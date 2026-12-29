<!--
  Copyright (c) 2025–2026 Maximilian Weißböck
  Licensed under the MIT License (see LICENSE file).
-->

<!--

    This reusable template displays a list of acquired time cheques.

    Usage:
    @template.components.list-timecheques-component(member = member, timeCheques = List<TimeCheque>, fullDate = Boolean.FALSE)

    Parameters:
    - timeCheques: List<TimeCheque>

-->


@import java.util.List

@import static eu.nabahilfe.webapp.system.DateFormatter.*
@import static eu.nabahilfe.webapp.system.NumberFormatter.*
@import eu.nabahilfe.webapp.timecheques.TimeCheque

@import eu.nabahilfe.webapp.members.Member

@param Member member
@param List<TimeCheque> timeCheques
@param Boolean fullDate = Boolean.FALSE


@if(timeCheques != null)
    <div class="card">
        <div class="card-body">
            <p class="card-text"><strong>${member.getName()} - Gekaufte Zeitschecks</strong></p>

            <table class="table table-hover table-sm" id="memberTable">
                <thead>
                    <tr>
                        <th scope="col">Datum</th>
                        <th scope="col">Erstellt von</th>
                        <th scope="col" class="text-end">h</th>
                        <th scope="col" class="text-end">&euro;</th>
                    </tr>
                </thead>
                <tbody class="table-group-divider">
                    @for (TimeCheque tc : timeCheques)
                        <tr>
                            @if(Boolean.TRUE.equals(fullDate))
                                <td scope="row">${dateDE(tc.getTransactionDate())}</td>
                            @else
                                <td scope="row">${dateMMMDD(tc.getTransactionDate())}</td>
                            @endif
                            <td scope="row">${tc.getCreatedBy().getName()}</td>
                            <td scope="row" class="text-end">${tc.getHours()}</td>
                            <td scope="row" class="text-end">${numberDE(tc.getAmount())}</td>
                        </tr>
                    @endfor
                </tbody>
            </table>

        </div>
    </div>
@endif