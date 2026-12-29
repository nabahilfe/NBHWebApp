<!--
  Copyright (c) 2025–2026 Maximilian Weißböck
  Licensed under the MIT License (see LICENSE file).
-->

<!--
    A reusable template to display given time transfers.

    Usage:
    @template.components.list-timetransfers-given-component(member = Member, transfersGiven = List<TimeTransfer>)

    Parameters:
    - timeTransfers: List<TimeTransfer>

-->

@import java.util.List

@import static eu.nabahilfe.webapp.system.DateFormatter.*
@import static eu.nabahilfe.webapp.jte.TemplateHelpers.*

@import eu.nabahilfe.webapp.timetransfers.TimeTransfer
@import eu.nabahilfe.webapp.members.Member

@param Member member
@param List<TimeTransfer> transfersGiven


<div class="card">
    <div class="card-body">
        <p class="card-text"><strong>${member.getName()} - übergebene Zeitschecks</strong></p>
        <div class="table-responsive">

            <table class="table table-hover table-sm" id="memberTable">
                <thead>
                    <tr>
                        <th scope="col">Datum</th>
                        <th scope="col">an</th>
                        <th scope="col">Kategorie</th>
                        <th scope="col" class="text-end">h</th>
                    </tr>
                </thead>
                <tbody class="table-group-divider">
                    @if(transfersGiven != null)
                        @for (TimeTransfer tt : transfersGiven)
                            <tr>
                                <td scope="row">${dateMMMDD(tt.getDateOfService())}</td>
                                <td scope="row">${boldMemberNameIfSameId(member.getId(), tt.getToMember())}</td>
                                <td scope="row">${tt.getOffer().getDescription()}@if(tt.getNote() != null && !tt.getNote().isEmpty())<div class="small text-muted">${tt.getNote()}</div>@endif</td>
                                <td scope="row" class="text-end">${tt.getHours()}</td>
                            </tr>
                        @endfor
                    @endif
                </tbody>
            </table>
        </div>
    </div>
</div>