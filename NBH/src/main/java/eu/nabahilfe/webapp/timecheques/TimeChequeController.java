/*
 * Copyright (c) 2025–2026 Maximilian Weißböck
 * Licensed under the MIT License (see LICENSE file).
 */

package eu.nabahilfe.webapp.timecheques;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttributes;

import eu.nabahilfe.webapp.domaintypes.AmountDomainType;
import eu.nabahilfe.webapp.domaintypes.AmountDomainValueRepository;
import eu.nabahilfe.webapp.email.EmailComposer;
import eu.nabahilfe.webapp.email.EmailService;
import eu.nabahilfe.webapp.members.Member;
import eu.nabahilfe.webapp.members.MemberRepository;
import eu.nabahilfe.webapp.security.SecurityUtils;
import eu.nabahilfe.webapp.system.NbhConst;
import eu.nabahilfe.webapp.timetransfers.TimeTransferRepository;
import jakarta.transaction.Transactional;

@Controller
@RequestMapping("/timecheques")
@SessionAttributes("timeCheque")
public class TimeChequeController {

    private static final Logger log = LoggerFactory.getLogger(TimeChequeController.class);

    private final TimeChequeRepository timeChequeRepository;
    private final MemberRepository memberRepository;
    private final SecurityUtils securityUtils;
    private final AmountDomainValueRepository amountDomainValueRepository;
    private final TimeTransferRepository timeTransferRepository;

    private final EmailService emailService;
    private final EmailComposer emailComposer;

    // ...existing code...

    public TimeChequeController(TimeChequeRepository timeChequeRepository, MemberRepository memberRepository,
            TimeChequeRepository timeCheckRepository, SecurityUtils securityUtils, EmailService emailService,
            EmailComposer emailComposer,
            AmountDomainValueRepository amountDomainValueRepository,
            TimeTransferRepository timeTransferRepository) {
        this.timeChequeRepository = timeChequeRepository;
        this.memberRepository = memberRepository;
        this.securityUtils = securityUtils;
        this.emailService = emailService;
        this.emailComposer = emailComposer;
        this.amountDomainValueRepository = amountDomainValueRepository;
        this.timeTransferRepository = timeTransferRepository;
    }

    // FIXME: add @Attribute methods to populate Model with common data

    // --------------------
    // LIST & DETAIL
    // --------------------

    @PreAuthorize("hasRole('USER')")
    @GetMapping("/{id}")
    @SuppressWarnings("unused")
    String viewTimeCheque(final Model model, @PathVariable Long id) {

        // Check if user has ADMIN or TIME_KEEPER or EXECUTIVE_MEMBER role - all of them
        // are TimeKeepers
        boolean isTimeKeeper = SecurityContextHolder.getContext().getAuthentication()
                .getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_TIME_KEEPER")
                        || a.getAuthority().equals("ROLE_EXECUTIVE_MEMBER"));

        TimeCheque tc = timeChequeRepository.findById(id).orElse(null);
        if (tc == null) {
            model.addAttribute("status", 404);
            model.addAttribute("error", "Not Found");
            model.addAttribute("message", "Zeitscheck mit ID " + id + " nicht gefunden.");
            return "error";
        }

        // If user is not a timeKeeper, only allow viewing own TimeCheques
        if (!isTimeKeeper && !securityUtils.isAuthenticatedAndMatches(tc.getAssignedTo().getId())) {
            return "redirect:/statuscode/403";
        }

        Member member = memberRepository.findById(tc.getAssignedTo().getId()).orElse(null);
        if (member == null) {
            model.addAttribute("status", 404);
            model.addAttribute("error", "Not Found");
            model.addAttribute("message", "Mitglied mit ID " + tc.getAssignedTo().getId() + " nicht gefunden.");
            return "error";
        }

        model.addAttribute("timeCheque", tc);
        model.addAttribute("member", member);
        model.addAttribute("purchasedTimeCheques",
                timeChequeRepository.findAllByAssignedTo_IdOrderByTransactionDateDesc(member.getId()));

        return "timecheques/summary-timecheque";

    }

    @PreAuthorize("hasAnyRole('ADMIN', 'TIME_KEEPER', 'AUDITOR', 'TREASURER', 'EXECUTIVE_MEMBER')")
    @GetMapping("/unaccounted")
    @SuppressWarnings("unused")
    String listUnaccountedTimeCheques(final Model model) {
        log.debug("Listing unaccounted TimeCheques");
        model.addAttribute("timeCheques",
                timeChequeRepository.findAllByAccountedBy_IdIsNullAndAmountGreaterThanOrderByTransactionDateAsc(0.0));
        log.debug("Found {} unaccounted TimeCheques", ((java.util.List<?>) model.getAttribute("timeCheques")).size());
        return "timecheques/list-unaccounted-timecheques";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/statistics")
    @SuppressWarnings("unused")
    String statistics(final Model model, @RequestParam(required = false) Integer year) {
        // year=0 is the sentinel for "Alle Jahre" (all years)
        boolean allYears = (year != null && year == 0);
        int selectedYear = allYears ? 0 : (year != null ? year : LocalDate.now().getYear());
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("hoursRanking", memberRepository.findAccumulatedHoursRanking());
        if (allYears) {
            org.springframework.data.domain.Pageable top20 = org.springframework.data.domain.PageRequest.of(0, 20);
            model.addAttribute("stats", timeChequeRepository.findStatsAllYears(top20));
            model.addAttribute("transferStats", timeTransferRepository.findEarnedHoursStatsAllYears(top20));
            model.addAttribute("givenStats", timeTransferRepository.findGivenHoursStatsAllYears(top20));
        } else {
            model.addAttribute("stats", timeChequeRepository.findStatsByYear(selectedYear));
            model.addAttribute("transferStats", timeTransferRepository.findEarnedHoursStatsByYear(selectedYear));
            model.addAttribute("givenStats", timeTransferRepository.findGivenHoursStatsByYear(selectedYear));
        }
        return "timecheques/time-cheque-statistics";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/booking-report")
    @SuppressWarnings("unused")
    String bookingReport(final Model model) {
        org.springframework.data.domain.Pageable top50 = org.springframework.data.domain.PageRequest.of(0, 50);
        model.addAttribute("bookings", timeTransferRepository.findForeignBookingsOrderByCreatedAtDesc(top50));
        return "timecheques/time-cheque-booking-report";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'BOARD_MEMBER')")
    @GetMapping("/self-booking-report")
    @SuppressWarnings("unused")
    String selfBookingReport(final Model model) {
        org.springframework.data.domain.Pageable top50 = org.springframework.data.domain.PageRequest.of(0, 50);
        model.addAttribute("bookings", timeTransferRepository.findSelfBookingsOrderByCreatedAtDesc(top50));
        return "timecheques/time-cheque-self-booking-report";
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'EXECUTIVE_MEMBER', 'TREASURER', 'BOARD_MEMBER')")
    @GetMapping("/category-statistics")
    @SuppressWarnings("unused")
    String categoryStatistics(final Model model, @RequestParam(required = false) Integer year) {
        boolean allYears = (year != null && year == 0);
        int selectedYear = allYears ? 0 : (year != null ? year : LocalDate.now().getYear());
        model.addAttribute("selectedYear", selectedYear);
        if (allYears) {
            org.springframework.data.domain.Pageable top20 = org.springframework.data.domain.PageRequest.of(0, 20);
            model.addAttribute("categoryStats", timeTransferRepository.findStatsByOfferAllYears(top20));
        } else {
            model.addAttribute("categoryStats", timeTransferRepository.findStatsByOfferAndYear(selectedYear));
        }
        return "timecheques/time-cheque-category-statistics";
    }

    // --------------------
    // CREATE NEW
    // --------------------

    // Create TimeCheque for specific Member
    @PreAuthorize("hasAnyRole('ADMIN', 'TIME_KEEPER', 'EXECUTIVE_MEMBER')")
    @GetMapping("/new")
    @SuppressWarnings("unused")
    String addTimeCheque(final Model model, @RequestParam Long memberId) {

        Member member = memberRepository.findById(memberId).orElse(null);
        if (member == null) {
            model.addAttribute("status", 404);
            model.addAttribute("error", "Not Found");
            model.addAttribute("message", "Mitglied mit ID " + memberId + " nicht gefunden.");
            return "error";
        }

        TimeCheque tc = createNewTimeCheque(member);

        model.addAttribute("timeCheque", tc);
        model.addAttribute("purchasedTimeCheques",
                timeChequeRepository.findAllByAssignedTo_IdOrderByTransactionDateDesc(memberId));
        model.addAttribute("pricePerHour", resolveTimechequeeFeePerHour(LocalDate.now()).floatValue());

        String validationError = validateTimeChequeBuying(member, false);
        if (validationError != null) {
            model.addAttribute("errorMessage", validationError);
            log.debug("Validation error for TimeCheque for Member id={}: {}", memberId, validationError);
        }

        return "timecheques/create-timecheque";
    }

    // Create TimeCheque for self Member
    @PreAuthorize("hasRole('USER')")
    @GetMapping("/newfromself/{memberId}")
    @SuppressWarnings("unused")
    String addSelfTimeCheque(final Model model, @PathVariable Long memberId) {

        // For security, only allow access to buy timecheques where the current user is
        // the logged in user
        if (!securityUtils.isAuthenticatedAndMatches(memberId)) {
            return "redirect:/statuscode/403";
        }

        Member member = memberRepository.findById(memberId).orElse(null);
        if (member == null) {
            model.addAttribute("status", 404);
            model.addAttribute("error", "Not Found");
            model.addAttribute("message", "Mitglied mit ID " + memberId + " nicht gefunden.");
            return "error";
        }

        TimeCheque tc = createNewTimeCheque(member);

        model.addAttribute("timeCheque", tc);
        model.addAttribute("purchasedTimeCheques",
                timeChequeRepository.findAllByAssignedTo_IdOrderByTransactionDateDesc(memberId));
        model.addAttribute("pricePerHour", resolveTimechequeeFeePerHour(LocalDate.now()).floatValue());

        String validationError = validateTimeChequeBuying(member, true);
        if (validationError != null) {
            model.addAttribute("errorMessage", validationError);
            log.debug("Validation error for TimeCheque for Member id={}: {}", memberId, validationError);
        }

        return "timecheques/create-timecheque";
    }

    // Save the new TimeCheque and update Member's accumulated hours

    @PreAuthorize("hasRole('USER')")
    @Transactional(rollbackOn = Exception.class)
    @PostMapping
    @SuppressWarnings("unused")
    String saveTimeCheque(final Model model, @RequestParam LocalDate orderDate, @RequestParam int hours) {

        TimeCheque tc = (TimeCheque) model.getAttribute("timeCheque");
        tc.setTransactionDate(orderDate);
        tc.setHours(hours);
        BigDecimal pricePerHour = resolveTimechequeeFeePerHour(orderDate);
        tc.setAmount(hours <= 5 ? BigDecimal.valueOf(0) : pricePerHour.multiply(BigDecimal.valueOf(hours)));
        timeChequeRepository.save(tc);

        // BusinessRule: Update Member's accumulated hours
        if (tc.getAssignedTo().getAccumulatedHours() == null) {
            tc.getAssignedTo().setAccumulatedHours(0);
        }
        Integer newHours = tc.getAssignedTo().getAccumulatedHours() + tc.getHours();
        tc.getAssignedTo().setAccumulatedHours(newHours);
        memberRepository.save(tc.getAssignedTo());

        if (tc.getAssignedTo().getEmail() != null && !tc.getAssignedTo().getEmail().isBlank()) {
            emailService.sendEmailHtml(emailComposer.composeTimeChecksBought(
                    tc.getAssignedTo().getEmail(), tc.getAssignedTo().getEmailSalutation(),
                    tc.getCreatedBy().getEmail(), tc.getCreatedBy().getName(),
                    tc.getHours(), tc.getAmount().doubleValue()));
        } else {
            log.debug("Member id={} has no email address, cannot send TimeCheque purchase confirmation email",
                    tc.getAssignedTo().getId());
        }

        model.addAttribute("successMessage", "Zeitscheck mit " + tc.getHours() + "h wurde hinzugefügt.");

        log.debug("TimeCheque saved: {}", tc);

        return "redirect:/timecheques/" + tc.getId();
    }

    // --------------------
    // helper methods
    // --------------------

    private TimeCheque createNewTimeCheque(Member member) {
        // Validate Member ist neither Administrator nor Sozialkonto
        if (member.isSozialkonto()) {
            throw new IllegalCallerException("Für das Sozialkonto können keine Zeitschecks erstellt werden.");
        }
        if (member.isSystemAdmin()) {
            throw new IllegalCallerException("Für System Administratoren können keine Zeitschecks erstellt werden.");
        }

        // Business Rule: TimeCheques can only be purchased if Member has less than 5
        // accumulated hours, except for the first TimeCheque, which is free of charge.
        int existingTimeCheques = timeChequeRepository.countByAssignedTo(member);
        if (existingTimeCheques == 0 && (!member.isImportedMember())) {
            log.debug("Member id={} has no existing TimeCheques, is not imported Member, using first hours of {}",
                    member.getId(), NbhConst.FIRST_TIME_CHEQUE_HOURS);
            return createTimeCheque(NbhConst.FIRST_TIME_CHEQUE_HOURS, member);
        }
        log.debug("Member id={} has {} existing TimeCheques, using regular hours of {}", member.getId(),
                existingTimeCheques, NbhConst.REGULAR_TIME_CHEQUE_HOURS);
        return createTimeCheque(NbhConst.REGULAR_TIME_CHEQUE_HOURS, member);
    }

    private TimeCheque createTimeCheque(int timeChequeHours, Member member) {
        TimeCheque tc = new TimeCheque();
        tc.setHours(timeChequeHours);
        BigDecimal pricePerHour = resolveTimechequeeFeePerHour(LocalDate.now());
        tc.setAmount(timeChequeHours <= 5 ? BigDecimal.valueOf(0)
                : pricePerHour.multiply(BigDecimal.valueOf(timeChequeHours)));
        tc.setAssignedTo(member);
        tc.setTransactionDate(LocalDate.now());
        log.debug("\nCreated TimeCheque: {}", tc);
        return tc;
    }

    private BigDecimal resolveTimechequeeFeePerHour(LocalDate date) {
        return amountDomainValueRepository
                .findByCodeAndDate(AmountDomainType.TIMECHEQUE_FEE.name(), date)
                .map(adv -> adv.getAmount())
                .orElseThrow(() -> new IllegalStateException(
                        "Kein TIMECHEQUE_FEE Eintrag für das Datum " + date
                                + " gefunden. Wenden dich an den System Administrator! Einstellungen > Gebühren-Sätze da fehlen die Wert!"));
    }

    private String validateTimeChequeBuying(Member member, boolean isSelfPurchase) {

        // Business Rule: Self-purchase of TimeCheques only allowed if directDebitAuthorization is true.
        if (isSelfPurchase && !member.getDirectDebitAuthorization()) {
            return "Selbstkauf von Zeitschecks ist nur möglich wenn eine Lastschriftgenehmigung vorliegt.";
        }

        int hours = Objects.requireNonNullElse(member.getAccumulatedHours(), 0);

        // Business Rule: TimeCheques can only be selfe-purchased if Member has max 5 accumulated hours
        if (isSelfPurchase && hours > NbhConst.MIN_HOURS_FOR_TIME_CHEQUE_BUY) {
            return "Zeitschecks können erst ab " + (NbhConst.MIN_HOURS_FOR_TIME_CHEQUE_BUY) 
                    + " Stunden Zeitguthaben erworben werden." 
                    + " Aktuelles Zeitguthaben ist höher: " + member.getAccumulatedHours() + " Stunden.";
        }

        // Business Rule: TimeCheques can only be purchased by exwcutive if Member has max 50 accumulated hours
        if (!isSelfPurchase && hours > NbhConst.MIN_HOURS_FOR_TIME_CHEQUE_EXECUTIVE_BUY) {
            return "Zeitschecks können erst ab " + (NbhConst.MIN_HOURS_FOR_TIME_CHEQUE_EXECUTIVE_BUY) 
                    + " Stunden Zeitguthaben erworben werden." 
                    + " Aktuelles Zeitguthaben ist höher: " + member.getAccumulatedHours() + " Stunden.";
        }

        return null;
    }

}
