/*
 * Copyright (c) 2025–2026 Maximilian Weißböck
 * Licensed under the MIT License (see LICENSE file).
 */

package eu.nabahilfe.webapp.members;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Period;
import java.time.Year;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttributes;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import eu.nabahilfe.webapp.accountings.AccountingEntry;
import eu.nabahilfe.webapp.accountings.AccountingRepository;
import eu.nabahilfe.webapp.accountings.TransactionType;
import eu.nabahilfe.webapp.domaintypes.AmountDomainType;
import eu.nabahilfe.webapp.domaintypes.AmountDomainValue;
import eu.nabahilfe.webapp.domaintypes.AmountDomainValueRepository;
import eu.nabahilfe.webapp.osm.NominatimService;
import eu.nabahilfe.webapp.security.SecurityUtils;
import eu.nabahilfe.webapp.system.NbhConst;
import eu.nabahilfe.webapp.timecheques.TimeChequeRepository;
import eu.nabahilfe.webapp.timetransfers.TimeTransferRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/members")
@SessionAttributes("searchTerm")
public class MemberController {

    private final MemberRepository memberRepository;
    private final RoleRepository roleRepository;
    private final TimeTransferRepository timeTransferRepository;
    private final TimeChequeRepository timeCheckRepository;
    private final SecurityUtils securityUtils;
    private final MembershipFeeRepository membershipFeeRepository;
    private final AmountDomainValueRepository amountDomainValueRepository;
    private final AccountingRepository accountingRepository;
    private final MemberBirthdayPdfService memberBirthdayPdfService;
    private final NominatimService nominatimService;
    private final AddressValidationService addressValidationService;

    private static final Logger log = LoggerFactory.getLogger(MemberController.class);

    public MemberController(MemberRepository memberRepository, RoleRepository roleRepository,
            TimeTransferRepository timeTransferRepository, TimeChequeRepository timeCheckRepository,
            SecurityUtils securityUtils, MembershipFeeRepository membershipFeeRepository,
            AmountDomainValueRepository amountDomainValueRepository, AccountingRepository accountingRepository,
            MemberBirthdayPdfService memberBirthdayPdfService, NominatimService nominatimService,
            AddressValidationService addressValidationService) {
        this.memberRepository = memberRepository;
        this.roleRepository = roleRepository;
        this.timeTransferRepository = timeTransferRepository;
        this.timeCheckRepository = timeCheckRepository;
        this.securityUtils = securityUtils;
        this.nominatimService = nominatimService;
        this.addressValidationService = addressValidationService;
        this.amountDomainValueRepository = amountDomainValueRepository;
        this.membershipFeeRepository = membershipFeeRepository;
        this.accountingRepository = accountingRepository;
        this.memberBirthdayPdfService = memberBirthdayPdfService;
    }

    @PreAuthorize("hasRole('USER')")
    @ModelAttribute("joiningDateMin")
    public String joiningDateMin() {
        return LocalDate.now().minusMonths(2).withDayOfMonth(1).toString();
    }

    @PreAuthorize("hasRole('USER')")
    @ModelAttribute("resignationDateMax")
    public String resignationDateMax() {
        LocalDate d = LocalDate.now().plusMonths(2);
        return d.withDayOfMonth(d.lengthOfMonth()).toString();
    }

    @PreAuthorize("hasRole('USER')")
    @ModelAttribute("member")
    public Member findMember(@PathVariable(required = false) Long id) {
        return id == null ? new Member()
                : memberRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("Member not found with id: " + id
                                + ". Please ensure the ID is correct and the member exists in the database."));
    }

    @SuppressWarnings("null")
    @PreAuthorize("hasRole('USER')")
    @ModelAttribute("roles")
    public List<Role> getAllRoles() {
        return roleRepository.findAllBy(Sort.by(Role::getRoleName).ascending())
                .stream()
                .filter(r -> !NbhConst.ADMIN_ROLE_NAME.equals(r.getRoleName()))
                .collect(java.util.stream.Collectors.toList());
    }

    @PreAuthorize("hasRole('USER')")
    @ModelAttribute("numberOfTimecheques")
    public Integer getNumberOfTimecheques(@ModelAttribute Member member) {
        if (member.getId() != null)
            return timeCheckRepository.countByAssignedTo(member);
        else
            return 0;
    }

    // ----------------------
    // SEARCH, LIST & DETAIL
    // ----------------------

    @PreAuthorize("hasAnyRole('ADMIN', 'TIME_KEEPER', 'AUDITOR', 'TREASURER', 'EXECUTIVE_MEMBER')")
    @GetMapping("/unaccounted-mbshipfees")
    @SuppressWarnings("unused")
    String listUnaccountedMembershipFees(final Model model) {
        log.debug("Listing unaccounted MembershipFees");
        model.addAttribute("membershipFees", membershipFeeRepository.findByAccountedByIsNullAndDoNotChargeFalse());
        log.debug("Found {} unaccounted MembershipFees",
                ((java.util.List<?>) model.getAttribute("membershipFees")).size());
        return "members/list-unaccounted-membershipfees";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/open-membership-fees")
    @SuppressWarnings("unused")
    String listOpenMembershipFees(final Model model, @RequestParam(required = false) Year year) {

        // year = (year != null) ? year : Year.now();
        year = Year.now();

        log.debug("Listing open MembershipFees for year {}", year);
        List<MembershipFeeOpenForm> open = membershipFeeRepository.findMembersWithoutFeeForYear(year);
        model.addAttribute("membershipFeesOpen", open);
        log.debug("Found {} open MembershipFees for year {}", open.size(), year);
        return "members/list-open-membership-fees";
    }

    @PreAuthorize("hasRole('USER')")
    @GetMapping("/search")
    public String searchMembers(@RequestParam String searchTerm, Model model, RedirectAttributes redirectAttributes) {
        // save current value of searchTerm
        model.addAttribute("searchTerm", searchTerm);
        log.debug("Searching Members by '{}'", searchTerm);
        searchTerm = searchTerm.trim();
        // Validate that the search term is at least 3 (non empty) characters long, set error msg if not
        if (searchTerm.length() < 3 && !searchTerm.equals("*")) {
            redirectAttributes.addFlashAttribute("errorMessage", "Es müssen mindestens 3 Buchstaben für die Mitgliedersuche eingegeben werden!");
        }
          
        return "redirect:/members";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/resigned")
    public String listResignedMembers(Model model, RedirectAttributes redirectAttributes,
            jakarta.servlet.http.HttpSession session) {
        // remove searchTerm from session so all resigned members are shown unfiltered
        session.removeAttribute("searchTerm");
        model.addAttribute("searchTerm", "");
        redirectAttributes.addFlashAttribute("resignedOnly", Boolean.TRUE);
        return "redirect:/members";
    }

    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping
    @SuppressWarnings("unused")
    String listAllMembersPaginated(final Model model,
            @RequestParam(required = false, defaultValue = "lastName") String orderBy,
            @RequestParam(required = false, defaultValue = "asc") String order,
            @RequestParam Optional<Integer> page, @RequestParam Optional<Integer> size,
            Authentication authentication, RedirectAttributes redirectAttributes) {

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(grantedAuthority -> grantedAuthority.getAuthority().equals("ROLE_ADMIN"));

        boolean isBoardMember = authentication.getAuthorities().stream()
                .anyMatch(grantedAuthority -> grantedAuthority.getAuthority().equals("ROLE_BOARD_MEMBER"));

        String searchTerm = (model.getAttribute("searchTerm") != null
                ? model.getAttribute("searchTerm").toString().trim()
                : "");

        // Convert '*' search term to '***' for admin/board member search
        if (searchTerm.equals("*")) {
            searchTerm = "***";
        }

        Boolean resignedOnly = (model.getAttribute("resignedOnly") != null
                && (Boolean) model.getAttribute("resignedOnly") ? Boolean.TRUE : Boolean.FALSE);

        if (searchTerm.trim().length() < 3 && !resignedOnly) {
            // we do not search if serachTerm is less than 3 chars
            // error set from searchMembers() will be shown in returned page
            return "members/list-members";
        }

        int currentPage = page.orElse(0);
        int pageSize = size.orElse(NbhConst.PAGINATION_PAGE_SIZE);

        log.debug("\nListing Members - page: {}, size: {}, orderBy: {}, order: {}, filter: '{}'",
                currentPage, pageSize, orderBy, order, searchTerm);

        Sort.Direction dir = order.equals("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort sort = Sort.by(dir, orderBy);

        PageRequest pageRequest = PageRequest.of(currentPage, pageSize, sort);
        Page<Member> memberPage;

        if (resignedOnly) {
            memberPage = memberRepository.findAllInactive(pageRequest);
        } 
        else {
            Integer memberNmbr = null;
            if (searchTerm.matches("\\d+")) {
                try {
                    memberNmbr = Integer.valueOf(searchTerm);
                } catch (NumberFormatException e) {
                    log.warn("Failed to parse searchTerm '{}' as member number, ignoring numeric search term", searchTerm);
                }
            }

            if ((isAdmin || isBoardMember) && searchTerm.equals("***")) {
                memberPage = memberRepository.findAllActive(pageRequest);
            } else {
                memberPage = memberRepository.findAllActiveByLastNameContainingIgnoreCaseOrFirstNameContainingIgnoreCaseOrMemberNmbr(
                        searchTerm, searchTerm, memberNmbr, pageRequest);
            }
        }

        model.addAttribute("memberPage", memberPage);
        model.addAttribute("searchTerm", searchTerm);
        model.addAttribute("orderBy", orderBy);
        model.addAttribute("order", order);

        redirectAttributes.addFlashAttribute("orderBy", orderBy);
        redirectAttributes.addFlashAttribute("order", order);

        log.debug("\nFound {} members matching serchTerm='{}' and sort='{}'", memberPage.getTotalElements(), searchTerm, sort);

        int totalPages = memberPage.getTotalPages();
        if (totalPages > 0) {
            List<Integer> pageNumbers = IntStream.rangeClosed(1, totalPages).boxed().collect(Collectors.toList());
            model.addAttribute("pageNumbers", pageNumbers);
        }

        if (resignedOnly)
            return "members/list-resigned-members";
        else
            return "members/list-members";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/{id}")
    @SuppressWarnings("unused")
    String editMember(final Model model, @PathVariable Long id, RedirectAttributes redirectAttributes,
            @RequestParam(required = false) Integer year,
            jakarta.servlet.http.HttpSession session) {
        Optional<Member> member = memberRepository.findById(id);

        if (member.isPresent() && isSystemAdmin(member.get())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Konten von System Administratoren können nicht geändert werden.");
            return "redirect:/members";
        }

        log.debug("Editing Member: {}", id);

        String sessionKey = "selectedYear_" + id;
        int resolvedYear;
        if (year != null) {
            resolvedYear = year;
            session.setAttribute(sessionKey, resolvedYear);
        } else {
            Object stored = session.getAttribute(sessionKey);
            resolvedYear = stored instanceof Integer ? (Integer) stored : LocalDate.now().getYear();
        }

        model.addAttribute("selectedYear", resolvedYear);
        model.addAttribute("receivedTimeTransfers",
                timeTransferRepository.findAllByToMember_IdAndYearOrderByDateOfServiceDesc(id, resolvedYear));
        model.addAttribute("givenTimeTransfers",
                timeTransferRepository.findAllByFromMember_IdAndYearOrderByDateOfServiceDesc(id, resolvedYear));
        model.addAttribute("purchasedTimeCheques",
                timeCheckRepository.findAllByAssignedTo_IdAndYearOrderByTransactionDateDesc(id, resolvedYear));
        return "members/detail-member";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/statistics")
    @SuppressWarnings("unused")
    String memberStatistics(final Model model) {
        // Merge joined and resigned counts by year into a combined list
        List<Object[]> joined = memberRepository.findJoinedCountPerYear();
        List<Object[]> resigned = memberRepository.findResignedCountPerYear();

        // Build a sorted map: year -> [joinedCount, resignedCount]
        java.util.TreeMap<Integer, long[]> byYear = new java.util.TreeMap<>();
        for (Object[] row : joined) {
            int year = ((Number) row[0]).intValue();
            byYear.computeIfAbsent(year, _ -> extracted())[0] = ((Number) row[1]).longValue();
        }
        for (Object[] row : resigned) {
            int year = ((Number) row[0]).intValue();
            byYear.computeIfAbsent(year, _ -> extracted())[1] = ((Number) row[1]).longValue();
        }

        model.addAttribute("memberStats", byYear);
        return "members/member-statistics";
    }

    private long[] extracted() {
        return new long[2];
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/registered")
    @SuppressWarnings("unused")
    String listRegisteredMembers(final Model model) {
        log.debug("Listing registered Members (password set)");
        List<Member> registeredMembers = memberRepository.findRegisteredMembersExcludingSystemAccounts();
        model.addAttribute("registeredMembers", registeredMembers);
        log.debug("Found {} registered Members", registeredMembers.size());
        return "members/list-registered-members";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/birthdays")
    @SuppressWarnings("unused")
    String listBirthdays(final Model model) {
        model.addAttribute("currentMonth", memberRepository.findBirthdaysByMonthOffset(0));
        model.addAttribute("nextMonth", memberRepository.findBirthdaysByMonthOffset(1));
        return "members/birthdays";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/birthdays/pdf")
    public ResponseEntity<byte[]> listBirthdaysPdf(@RequestParam(defaultValue = "0") int monthOffset) {
        LocalDate targetMonth = LocalDate.now().plusMonths(monthOffset);
        byte[] pdf = memberBirthdayPdfService.createPdf(
                memberRepository.findBirthdaysByMonthOffset(monthOffset), targetMonth.getYear(),
                targetMonth.getMonthValue());
        String fileName = "NBH-Geburtstagsliste-%d-%02d.pdf".formatted(targetMonth.getYear(),
                targetMonth.getMonthValue());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf);
    }

    @PreAuthorize("hasRole('USER')")
    @GetMapping("/mydata/{id}")
    @SuppressWarnings("unused")
    String myData(final Model model, @PathVariable Long id,
            @RequestParam(required = false) Integer year,
            jakarta.servlet.http.HttpSession session) {
        log.debug("Showing /users/mydata/{}", id);
        // Ensure that the member has only access to his own data
        // get current authenticated user from security context
        Member current = securityUtils.getCurrentUser();
        if (current == null) {
            model.addAttribute("errorMessage", "Nicht authentifiziert.");
            return "redirect:/login";
        }

        // verify requested id matches current session user by id and email
        // prefer centralized helper: authenticated + id match
        if (!securityUtils.isAuthenticatedAndMatches(id)) {
            // either not authenticated (handled above) or id mismatch
            log.warn("Unauthorized access attempt to /members/mydata/{} by user {}", id, current.getEmail());
            return "redirect:/statuscode/403";
        }

        // now safe to load the member record
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Member not found with id: " + id));

        // remember selected year in session; fall back to session value, then current
        // year
        String sessionKey = "selectedYear_" + id;
        int resolvedYear;
        if (year != null) {
            resolvedYear = year;
            session.setAttribute(sessionKey, resolvedYear);
        } else {
            Object stored = session.getAttribute(sessionKey);
            resolvedYear = stored instanceof Integer ? (Integer) stored : LocalDate.now().getYear();
        }

        model.addAttribute("selectedYear", resolvedYear);
        model.addAttribute("roleNames", member.getRole() != null ? member.getRole().getRoleName() : "Mitglied");
        model.addAttribute("receivedTimeTransfers",
                timeTransferRepository.findAllByToMember_IdAndYearOrderByDateOfServiceDesc(id, resolvedYear));
        model.addAttribute("givenTimeTransfers",
                timeTransferRepository.findAllByFromMember_IdAndYearOrderByDateOfServiceDesc(id, resolvedYear));
        model.addAttribute("purchasedTimeCheques",
                timeCheckRepository.findAllByAssignedTo_IdAndYearOrderByTransactionDateDesc(id, resolvedYear));
        return "members/view-member-data";
    }

    @PreAuthorize("hasRole('USER')")
    @Transactional(rollbackOn = Exception.class)
    @PostMapping("/mydata/data-sharing")
    @SuppressWarnings("unused")
    String updateDataSharing(@RequestParam(defaultValue = "false") boolean showAddress,
            @RequestParam(defaultValue = "false") boolean showEmail,
            @RequestParam(defaultValue = "false") boolean showPhoneNumber,
            RedirectAttributes redirectAttributes) {
        Long currentId = securityUtils.getCurrentUserId();
        if (currentId == null || !securityUtils.isAuthenticatedAndMatches(currentId)) {
            return "redirect:/login";
        }

        Member member = memberRepository.findById(currentId)
                .orElseThrow(() -> new IllegalArgumentException("Member not found with id: " + currentId));
        if (member.isSystemMember()) {
            return "redirect:/statuscode/403";
        }

        member.setShowAddress(showAddress);
        member.setShowEmail(showEmail);
        member.setShowPhoneNumber(showPhoneNumber);
        memberRepository.save(member);
        redirectAttributes.addFlashAttribute("successMessage", "Meine Datenfreigabe wurde gespeichert.");
        return "redirect:/members/mydata/" + currentId;
    }

    // --------------------
    // CREATE NEW, UPDATE
    // --------------------

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/new")
    @SuppressWarnings("unused")
    String newMember(final Model model) {
        log.debug("Creating new Member");
        return "members/detail-member";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @Transactional(rollbackOn = Exception.class)
    @PostMapping
    public String saveMember(Model model, @ModelAttribute @Valid Member member,
            BindingResult result, RedirectAttributes redirectAttributes) {

        log.debug("Will Save Member afer Validation: {}", member);

        // Protect System-Administrator member from being modified
        if (member.getId() != null && isSystemAdminById(member.getId())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Konten von System Administratoren können nicht geändert werden.");
            return "redirect:/members";
        }
        if (isReservedSystemAdminEmail(member.getEmail())) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Diese E-Mail-Adresse ist für System-Administratoren reserviert.");
            return "redirect:/members";
        }

        if (member.getId() != null && isSozialkonto(member)) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Das Sozialkonto kann nicht geändert werden.");
            return "redirect:/members";
        }

        String validationError = validateData(member);
        if (validationError != null) {
            model.addAttribute("errorMessage", validationError);
            return "members/detail-member";
        }

        String error = validateOnlyOneSozialkonto(member);
        if (error != null) {
            model.addAttribute("errorMessage", error);
            return "members/detail-member";
        }

        error = validateOnlyOneSysAdmin(member);
        if (error != null) {
            model.addAttribute("errorMessage", error);
            return "members/detail-member";
        }

        // ensure that no member can be created as system account
        member.setIsSystemAccount(false);

        if (member.getId() == null) {
            member.setMemberNmbr(getNextMemberNumber());
            if (member.getJoiningDate() == null) {
                member.setJoiningDate(LocalDate.now().withDayOfMonth(1));
            }
            member.setIsImportedMember(false);
        }

        log.debug("Saving Member: {}", member);

        member = trimAddressData(member);

        // we use OpenStreetMap Nominatim API to validate and geocode the member address
        String geoValidationDisplayName = nominatimService.validateAndUpdateMemberAddress(member);

        memberRepository.save(member);

        if (geoValidationDisplayName != null && !geoValidationDisplayName.isBlank()) {
            redirectAttributes.addFlashAttribute("geoValidationDisplayName", geoValidationDisplayName);
        }

        redirectAttributes.addFlashAttribute("numberOfTimecheques", timeCheckRepository.countByAssignedTo(member));
        redirectAttributes.addFlashAttribute("successMessage",
                "Daten für " + member.getName() + " wurden gespeichert.");

        log.debug("Member saved: {}", member);

        return "redirect:/members/" + member.getId();
    }

    private @Valid Member trimAddressData(@Valid Member member) {
        if (member.getStreet() != null) {
            member.setStreet(member.getStreet().trim());
        }
        if (member.getNumber() != null) {
            member.setNumber(member.getNumber().trim());
        }
        if (member.getStair() != null) {
            member.setStair(member.getStair().trim());
        }
        if (member.getDoor() != null) {
            member.setDoor(member.getDoor().trim());
        }
        if (member.getZip() != null) {
            member.setZip(member.getZip().trim());
        }
        if (member.getCity() != null) {
            member.setCity(member.getCity().trim());
        }
        return member;
    }

    private String validateOnlyOneSozialkonto(@Valid Member member) {
        if (member.isSozialkonto()
                && !memberRepository.findByFirstNameIgnoreCaseAndLastNameIgnoreCase(NbhConst.SOZIALKONTO_FIRST_NAME,
                        NbhConst.SOZIALKONTO_LAST_NAME).isEmpty()) {
            return "Es gibt bereits ein Sozialkonto, es kann kein weiteres Sozialkonto angelegt werden!";
        }

        return null;
    }

    private String validateOnlyOneSysAdmin(@Valid Member member) {
        if (member.isSystemAdmin()
                && !memberRepository.findByFirstNameIgnoreCaseAndLastNameIgnoreCase(NbhConst.ADMIN_ACCOUNT_FIRST_NAME,
                        NbhConst.ADMIN_ACCOUNT_LAST_NAME).isEmpty()) {
            return "Es gibt bereits einen System-Administrator, es kann kein weiterer System-Administrator angelegt werden!";
        }

        return null;
    }

    private Integer getNextMemberNumber() {
        Integer nmbr = memberRepository.findTopByOrderByMemberNmbrDesc()
                .map(m -> m.getMemberNmbr() + 1)
                .orElse(NbhConst.START_MEMBER_NUMBER);

        if (nmbr < NbhConst.START_MEMBER_NUMBER) {
            nmbr = NbhConst.START_MEMBER_NUMBER;
        }

        return nmbr;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @PostMapping("/{id}")
    public String updateMember(Model model, @ModelAttribute @Valid Member member,
            BindingResult result, @RequestParam(required = false) Long roleId,
            RedirectAttributes redirectAttributes, @PathVariable Long id) {
        log.debug("Update Member with id {}: {}", id, member);
        return saveMember(model, member, result, redirectAttributes);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @Transactional(rollbackOn = Exception.class)
    @PostMapping("/create-fees-batch")
    @SuppressWarnings("unused")
    String createFeesBatch(@RequestParam(required = false) List<Long> memberIds,
            @RequestParam(required = false) List<Boolean> doNotChargeFlags,
            RedirectAttributes redirectAttributes) {

        int count = memberIds == null ? 0 : memberIds.size();
        log.info("createFeesBatch called with {} members", count);

        if (memberIds != null) {

            Optional<AmountDomainValue> value = amountDomainValueRepository
                    .findByCodeAndDate(AmountDomainType.MEMBERSHIP_FEE.name(), LocalDate.now());
            if (value.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage",
                        "Es konnte kein gültiger Mitgliedsbeitrag gefunden werden. Die Konfiguration der Mitgliedsbeiträge prüfen!");
                return "redirect:/members/open-membership-fees";
            }

            for (int i = 0; i < memberIds.size(); i++) {

                Long memberId = memberIds.get(i);
                boolean doNotCharge = Boolean.TRUE.equals(doNotChargeFlags.get(i));
                log.info("-> memberId: {}, doNotCharge: {}", memberId, doNotCharge);

                MembershipFee fee = new MembershipFee();
                fee.setMember(memberRepository.findById(memberId)
                        .orElseThrow(() -> new IllegalArgumentException("Member not found with id: " + memberId)));
                fee.setForYear(Year.now());
                fee.setDoNotCharge(doNotCharge);
                fee.setTransactionDate(LocalDate.now());

                if (doNotCharge) {
                    fee.setAmount(BigDecimal.ZERO);
                    membershipFeeRepository.save(fee);

                    // create dummy accounting entry to mark this fee as accounted without actual
                    // financial transaction
                    AccountingEntry entry = new AccountingEntry();
                    entry.setAccountingDate(LocalDate.now());
                    entry.setAccountableName(fee.getAccountableName());
                    entry.setTransactionDate(LocalDate.now());
                    entry.setTransactionAmount(BigDecimal.ZERO);
                    entry.setTransactionType(TransactionType.INCOME.name());
                    entry.setAccountableName(entry.getAccountableName());
                    entry.setAccountableMember(fee.getMember());
                    entry.setDescription("Keinen Beitrag einheben für " + fee.getForYear());
                    accountingRepository.save(entry);
                } else {
                    fee.setAmount(value.get().getAmount());
                    membershipFeeRepository.save(fee);
                }
            }
        }

        log.info("Created {} MembershipFee records", count);

        redirectAttributes.addFlashAttribute("successMessage",
                "Beitragsvorschreibungen für " + count + " Mitglied(er) wurden erstellt.");
        return "redirect:/members/open-membership-fees";
    }

    // --------------------
    // LÖSCHEN
    // --------------------

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @Transactional(rollbackOn = Exception.class)
    @PostMapping("/delete/{id}")
    @SuppressWarnings("unused")
    String deletMember(Model model, @PathVariable Long id, RedirectAttributes redirectAttributes) {
        Optional<Member> member = memberRepository.findById(id);
        if (member.isPresent() && isSystemAdmin(member.get())) {
            redirectAttributes.addFlashAttribute("resignedOnly", Boolean.TRUE);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Konten von System Administratoren können nicht nicht gelöscht werden.");
            return "redirect:/members";
        }
        if (member.isPresent() && isSozialkonto(member.get())) {
            redirectAttributes.addFlashAttribute("resignedOnly", Boolean.TRUE);
            redirectAttributes.addFlashAttribute("errorMessage", "Das Sozialkonto kann nicht gelöscht werden.");
            return "redirect:/members";
        }

        Member m = member.orElseThrow(() -> new IllegalArgumentException("Member not found with id: " + id));
        Integer tcHours = Objects.requireNonNullElse(m.getAccumulatedHours(), 0);

        String error = transferTimeChequesToSozialkonto(m);
        if (error != null) {
            redirectAttributes.addFlashAttribute("resignedOnly", Boolean.TRUE);
            redirectAttributes.addFlashAttribute("errorMessage", error);
            return "redirect:/members";
        }

        anonymizeMemberData(member.get());

        redirectAttributes.addFlashAttribute("resignedOnly", Boolean.TRUE);
        redirectAttributes.addFlashAttribute("successMessage", "Mitgliedsdaten wurden anonymisiert und gelöscht, "
                + tcHours + " vorhandene Stunde(n) wurden zum Sozialkonto übertragen.");

        return "redirect:/members";
    }

    private void anonymizeMemberData(Member member) {
        member.setSalutation(null);
        member.setTitle(null);
        member.setInstitution(null);
        member.setBirthdate(LocalDate.parse("1900-01-01"));
        member.setFirstName("*");
        member.setLastName("*");
        member.setEmail(null);
        member.setPhoneNumber(null);
        member.setRole(null);
        member.setStreet("*");
        member.setNumber("*");
        member.setZip("*");
        member.setCity("*");
        member.setAccumulatedHours(null);
        member.setDirectDebitAuthorization(false);
        // do not overwrite memberNmbr, joiningDate and resignationDate to preserve
        // historical data and referential integrity
        memberRepository.save(member);
    }

    private String transferTimeChequesToSozialkonto(Member member) {
        if (Objects.requireNonNullElse(member.getAccumulatedHours(), 0) <= 0) {
            return null; // there are no time cheques to transfer
        }

        Member sozialkonto = memberRepository
                .findByFirstNameIgnoreCaseAndLastNameIgnoreCase(NbhConst.SOZIALKONTO_FIRST_NAME,
                        NbhConst.SOZIALKONTO_LAST_NAME)
                .stream().findFirst().orElse(null);
        if (sozialkonto == null) {
            log.error("Sozialkonto not found. Cannot transfer time cheques.");
            return "Kein Sozialkonto gefunden. Zeitgutscheine konnten nicht übertragen werden, löschen abgebrochen.";
        }

        if (sozialkonto.getAccumulatedHours() == null) {
            sozialkonto.setAccumulatedHours(0);
        }
        sozialkonto.setAccumulatedHours(sozialkonto.getAccumulatedHours() + member.getAccumulatedHours());
        member.setAccumulatedHours(0);

        memberRepository.save(sozialkonto);
        memberRepository.save(member);

        return null;
    }

    // ------------------
    // validating member data
    // ------------------

    private String validateData(Member member) {
        LocalDate currentDate = LocalDate.now();

        boolean hasSalutation = member.getSalutation() != null && !member.getSalutation().isBlank();
        boolean hasInstitution = member.getInstitution() != null && !member.getInstitution().isBlank();
        if (hasSalutation == hasInstitution)
            return "Bitte eine Anrede oder eine Institution eingeben!";

        // check age
        if (Period.between(member.getBirthdate(), currentDate).getYears() < NbhConst.MIN_MEMBER_AGE)
            return "Die Person ist noch nicht " + NbhConst.MIN_MEMBER_AGE + " Jahre alt!";

        // joiningDate rules (only for new members — existing members have a locked
        // joiningDate)
        if (member.getId() == null && member.getJoiningDate() != null) {
            LocalDate joiningDate = member.getJoiningDate();
            // must not be more than 2 months in the past (starting from the 1st of that
            // month)
            LocalDate earliestJoining = currentDate.minusMonths(2).withDayOfMonth(1);
            if (joiningDate.isBefore(earliestJoining))
                return "Das Beitrittsdatum darf nicht mehr als 2 Monate in der Vergangenheit liegen (frühestens: "
                        + earliestJoining + ").";
        }

        // resignationDate rules
        if (member.getResignationDate() != null) {
            LocalDate resignationDate = member.getResignationDate();
            // must be after joiningDate
            if (member.getJoiningDate() != null && !resignationDate.isAfter(member.getJoiningDate()))
                return "Das Austrittsdatum muss nach dem Beitrittsdatum liegen.";
            // must not be more than 2 months in the future
            LocalDate latestResignation = currentDate.plusMonths(2);
            latestResignation = latestResignation.withDayOfMonth(latestResignation.lengthOfMonth());
            if (resignationDate.isAfter(latestResignation))
                return "Das Austrittsdatum darf nicht mehr als 2 Monate in der Zukunft liegen (spätestens: "
                        + latestResignation + ").";
        }

        // phoneNumber rules
        if (member.getPhoneNumber() != null && !member.getPhoneNumber().isBlank()) {
            String phone = member.getPhoneNumber();
            if (!phone.matches("(\\+[1-9][0-9 ]*|0[0-9 ]*)"))
                return "Telefonnummer muss mit + (dann keine 0 vor der Vorwahl) oder 0 beginnen und darf nur Ziffern und Leerzeichen enthalten.";
        }

        // do not allow sysadmin in email
        if (isReservedSystemAdminEmail(member.getEmail()))
            return "Diese E-Mail-Adresse ist für System-Administratoren reserviert und kann nicht verwendet werden!";

        return null;
    }

    // ------------------
    // System-Konto protection
    // ------------------

    private boolean isSystemAdmin(Member member) {
        return member.isSystemAdmin() || isReservedSystemAdminEmail(member.getEmail());
    }

    private boolean isReservedSystemAdminEmail(String email) {
        return email != null && (email.regionMatches(true, 0, NbhConst.ADMIN_EMAIL_PREFIX, 0, NbhConst.ADMIN_EMAIL_PREFIX.length())
                || email.regionMatches(true, 0, NbhConst.ADMIN2_EMAIL_PREFIX, 0, NbhConst.ADMIN2_EMAIL_PREFIX.length()));
    }

    private boolean isSystemAdminById(Long id) {
        return memberRepository.findById(id)
                .map(this::isSystemAdmin)
                .orElse(false);
    }

    private boolean isSozialkonto(Member member) {
        return member.isSozialkonto();
    }

    // ------------------
    // Address validation
    // ------------------

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/validate-addresses")
    public String showValidateAddressesPage(final Model model) {
        long unvalidatedCount = memberRepository.countActiveUnvalidatedMembers();
        long totalActiveCount = memberRepository.countActiveMembers();
        model.addAttribute("unvalidatedCount", unvalidatedCount);
        model.addAttribute("totalActiveCount", totalActiveCount);
        log.debug("Showing address validation page, {} unvalidated addresses found (of {} active members)",
                unvalidatedCount, totalActiveCount);
        return "members/validate-addresses";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/validate-addresses/stream")
    public SseEmitter streamValidateAddresses() {
        log.debug("Starting address validation stream (unvalidated only)");
        return addressValidationService.validateAllUnvalidatedAddresses();
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER')")
    @GetMapping("/validate-addresses/stream-all")
    public SseEmitter streamRevalidateAllAddresses() {
        log.debug("Starting address validation stream (all active members)");
        return addressValidationService.validateAllAddresses();
    }

}
