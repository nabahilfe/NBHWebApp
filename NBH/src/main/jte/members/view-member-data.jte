<!--
  Copyright (c) 2025–2026 Maximilian Weißböck
  Licensed under the MIT License (see LICENSE file).
-->

@import eu.nabahilfe.webapp.system.GlobalModelAttributes
@import java.util.List

@import static eu.nabahilfe.webapp.system.DateFormatter.*

@import eu.nabahilfe.webapp.members.Member
@import eu.nabahilfe.webapp.timetransfers.TimeTransfer
@import eu.nabahilfe.webapp.timecheques.TimeCheque

@param Member member
@param String roleNames
@param List<TimeCheque> purchasedTimeCheques
@param List<TimeTransfer> receivedTimeTransfers
@param List<TimeTransfer> givenTimeTransfers

@param java.lang.String action

@param java.lang.String successMessage = null
@param java.lang.String errorMessage = null

@param int selectedYear


@param eu.nabahilfe.webapp.security.CsrfHiddenInput csrfHiddenInput
@param eu.nabahilfe.webapp.security.ViewContext ctxt
@param GlobalModelAttributes globalModelAttributes


@template.layout.mainpage(
    globalModelAttributes = globalModelAttributes,
    csrfHiddenInput = csrfHiddenInput,
    ctxt = ctxt,
    content = @`

    <div class="container d-flex justify-content-center">
        <div class="row">
            <div class="col-auto">
                <div class="card shadow" style="background-color: #ECFEFF;">

                    <div class="card-body">

                        <div class="card-text">
                            @if((member.getSalutation() != null && !member.getSalutation().isEmpty()) || (member.getTitle() != null && !member.getTitle().isEmpty()))
                                <div>
                                    @if((member.getSalutation() != null && !member.getSalutation().isEmpty()) || (member.getTitle() != null && !member.getTitle().isEmpty()))
                                        ${member.getSalutation() != null ? member.getSalutation() + " " : ""}${member.getTitle() != null ? member.getTitle() + " " : ""}
                                    @endif
                                </div>
                            @endif

                            <div style="font-size: 120%;"><strong>${member.getFirstName()} ${member.getLastName()}</strong></div>
                            <div class="mb-2"><small class="fst-italic">${roleNames}</small></div>

                            <p>
                                ${member.getStreet() + " " + member.getFullNumber()}<br/>
                                ${member.getZip() + " " + member.getCity()}
                            </p>

                            <p>
                                Geburtstag: ${dateReverseDE(member.getBirthdate())}
                                @if(member.getEmail() != null)
                                    <br/>
                                     E-Mail: <a href="mailto:${member.getEmail()}">${member.getEmail()}</a>
                                @endif
                                @if(member.getPhoneNumber() != null)
                                    <br/>
                                    Telefon: ${member.getPhoneNumber()}
                                @endif
                            </p>
                            <div>
                                Mitgliedsnummer: ${member.getMemberNmbr()}
                                <br/>
                                Mitglied seit: ${dateReverseDE(member.getJoiningDate())}
                                <br/>
                                Einziehungsauftrag: <strong>${member.getEinziehungsauftrgJaNein()}</strong>
                                <br/>
                                Stundenguthaben: <strong>${member.getAccumulatedHours() != null ? member.getAccumulatedHours() + "" : "0"} h</strong>
                            </div>
                            @if(! member.isSystemMember())
                                <hr/>
                                <div class="text-center">
                                    <p class="text-center">
                                        Klicke den folgenden Button um
                                        <br/>deine Datenfreigabe zu
                                        <br/>kontrollieren und zu verwalten.
                                    </p>

                                    <button type="button" class="btn btn-success" data-bs-toggle="modal" data-bs-target="#dataSharingModal">
                                       <i class="bi bi-check-square"></i> Meine Datenfreigabe
                                    </button>
                                </div>

                                <!-- Desktop only content -->
                                <div class="d-none d-md-block">
                                    <hr/>
                                    <!-- download a personalized Zeitscheck.pdf -->
                                    <form action="/download/timecheque-pdf" method="get">
                                        <input type="hidden" name="memberId" value="${member.getId()}">
                                        <div class="text-center">
                                           <button type="submit" class="btn btn-primary bi-download"> Zeitschecks herunterladen</button>
                                        </div>
                                    </form>
                                </div>
                            @endif
                        </div>

                    </div>
                </div>
            </div>
        </div>
    </div>

    @if(! member.isSystemMember())
        <div class="modal fade" id="dataSharingModal" tabindex="-1" aria-labelledby="dataSharingModalLabel" aria-hidden="true">
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content">
                    <form id="dataSharingForm" action="/members/mydata/data-sharing" method="post">
                        ${csrfHiddenInput}
                        <div class="modal-header" style="background-color: #77DD77;">
                            <h1 class="modal-title fs-5" id="dataSharingModalLabel">Datenfreigabe</h1>
                        </div>
                        <div class="modal-body">
                            <p>Wähle aus, welche deiner Daten für andere Vereinsmitglieder sichtbar sein sollen:</p>
                            <div class="form-check form-check-inline">
                                <input class="form-check-input" type="checkbox" name="showAddress" id="showAddress"
                                       checked="${Boolean.TRUE.equals(member.getShowAddress())}">
                                <label class="form-check-label" for="showAddress">Adresse</label>
                            </div>
                            <div class="form-check form-check-inline">
                                <input class="form-check-input" type="checkbox" name="showEmail" id="showEmail"
                                       checked="${Boolean.TRUE.equals(member.getShowEmail())}">
                                <label class="form-check-label" for="showEmail">E-Mail</label>
                            </div>
                            <div class="form-check form-check-inline">
                                <input class="form-check-input" type="checkbox" name="showPhoneNumber" id="showPhoneNumber"
                                       checked="${Boolean.TRUE.equals(member.getShowPhoneNumber())}">
                                <label class="form-check-label" for="showPhoneNumber">Telefon</label>
                            </div>

                            <p class="text-muted small mt-3">
                                <strong>Warum sollte ich meine Daten freigeben?</strong> 
                                <br>Damit andere Vereinsmitglieder sicher zu dir finden und dich einfach kontaktieren können!
                            </p>
                        </div>
                        <div class="modal-footer">
                            <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Abbrechen</button>
                            <button type="submit" class="btn btn-primary">Speichern</button>
                        </div>
                    </form>
                </div>
            </div>
        </div>
        <script>
            document.getElementById('dataSharingModal').addEventListener('hidden.bs.modal', function () {
                document.getElementById('dataSharingForm').reset();
            });
        </script>
    @endif

    <br/>
    @template.components.display-statusmessage(successMessage, errorMessage)

    <hr/>
    <div class="text-center">
        <h5>Meine Zeitschecks</h5>
    </div>

    @template.components.list-timecheque-data-component(member = member, timeCheques = purchasedTimeCheques, transfersGiven = givenTimeTransfers,
            transfersReceived = receivedTimeTransfers, selectedYear = selectedYear)


`)