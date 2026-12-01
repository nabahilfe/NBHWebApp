<!--
  Copyright (c) 2025–2026 Maximilian Weißböck
  Licensed under the MIT License (see LICENSE file).
-->

@import eu.nabahilfe.webapp.system.GlobalModelAttributes
@import eu.nabahilfe.webapp.members.Role
@import eu.nabahilfe.webapp.system.NbhConst

@param java.util.List<Role> roles

@param java.lang.String successMessage = null
@param java.lang.String errorMessage = null

@param String fullUsername = null
@param String username = null
@param Boolean isAuthenticated = false


@param eu.nabahilfe.webapp.security.CsrfHiddenInput csrfHiddenInput
@param eu.nabahilfe.webapp.security.ViewContext ctxt
@param GlobalModelAttributes globalModelAttributes


@template.layout.mainpage(
    globalModelAttributes = globalModelAttributes,
    csrfHiddenInput = csrfHiddenInput,
    ctxt = ctxt,
    content = @`

    <h3>Rollen und Berechtigungen für Mitglieder
        <button type="button" class="btn btn-link" data-bs-toggle="modal" data-bs-target="#helpModal">
            Erklärung zu den Rollen und Berechtigungen
        </button>
    </h3>

    <br/>

    <!-- Modal help dialog -->
    <div class="modal fade" id="helpModal" tabindex="-1">
      <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg">
        <div class="modal-content">
          <div class="modal-header" style="background-color: #77DD77;">
            <h5 class="modal-title fs-5">Rollen und Berechtigungen</h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
          </div>
          <div class="modal-body">
            <p>Die <b>Rollen</b> bieten einerseitzs die Möglichkeit <b>Bezeichnungen für Funktionen</b> zu vergeben,
                andererseits sind damit auch <b>bestimmte Berechtigungen</b> vebunden.</p>
            <ul>
              <li><b>Vorstand</b> - kann Mitglieder und Zeitschecks verwalten, Rechnungen und Spenden erfassen sowie Kassaführung einsehen.</li>
              <li><b>Schriftführer</b> - kann Content bearbeiten, Protokolle erstellen und verwalten.</li>
              <li><b>Kassier</b> - kann Zahlungen erfassen und die Kassaführung verwalten.</li>
              <li><b>Prüfer</b> - kann Zahlungen und Kassaführung einsehen.</li>
              <li><b>Zeitschecks</b> - eine Zusatzberechtigung, kann Zeitschecks erfassen und verwalten.</li>
              <li><b>Administrator</b> - kann alles einsehen, erfassen und verwalten.</li>
              <li><b>Sonstiges</b> - wie ein einfaches Mitglied, nur eigene Daten einsehen, Mitglieder suchen, Stunden übertragen.</li>
             </ul>
             <p>Einer <b>Rolle</b> können auch <b>mehrere Berechtigungen</b> zugeordnet werden, z.B. Obmann/Obfrau auch die Berechtigung für Zeitschecks,
                oder ein Schriftführer könnte auch Administrator sein.</p>
             <p>Die Funktionen <b>Zeitschecks</b> muss immer mit einer Vereins-Funktion wie Vorstand, Schriftführer oder Kassier kombiniert werden.</p>
             <b>Die Funktionen <i>Prüfer</i> und <i>Sonstiges</i> lassen sich <i>nicht</i> mit anderen Berechtigungen kombinieren!</b>
             <br/><br/>
             <p><i>Hinweis:<br/>
                Rollen können nur von Administratoren bearbeitet werden.</i>
             </p>
          </div>
        </div>
      </div>
    </div>




    <!-- Display all Role records -->
    <table class="table table-bordered table-hover table-sm shadow h-100" id="memberTable">
      <thead class="table-light">
        <tr>
          <th scope="col">Rolle und Berechtigungen</th>
          <th scope="col" class="text-center">Vorstand</th>
          <th scope="col" class="text-center">Schriftführer</th>
          <th scope="col" class="text-center">Kassier</th>
          <th scope="col" class="text-center">Prüfer</th>
          <th scope="col" class="text-center">Zeitschecks️</th>
          <th scope="col" class="text-center">Administrator</th>
          <th scope="col" class="text-center">Sonstiges</th>
          <th scope="col" class="text-center">Edit</th>
          <th scope="col" class="text-center">Delete</th>
        </tr>
      </thead>

      <tbody>
        @for (Role role : roles)
        <tr>
          <td scope="row">${role.getRoleName()}</td>
          <td class="text-center">@if(role.getIsExecutiveMember())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsSecretary())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsTreasurer())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsAuditor())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsTimeKeeper())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsAdmin())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">@if(role.getIsMiscellaneous())<i class="bi bi-check-lg"></i>@endif</td>
          <td class="text-center">
            @if(!role.getRoleName().equals(NbhConst.ADMIN_ROLE_NAME))
                <a class="btn btn-outline-primary btn-sm bi-pencil"
                   href="/roles/${role.getId()}"
                   role="button"></a>
            @endif
          </td>
          <td class="text-center">
            @if(!role.getRoleName().equals(NbhConst.ADMIN_ROLE_NAME))
              <!-- we need an ordinary botton her for the modal dismiss/confirm popup -->
              <button type="button" class="btn btn-outline-danger btn-sm bi-x-lg" data-bs-toggle="modal" data-bs-target="#confirmDeleteModal"
                  data-item-id="${role.getId()}"></button>
            @endif
          </td>
        </tr>
        @endfor
      </tbody>
    </table>

    <!-- Modal confirm delete dialog -->
    <div class="modal fade" id="confirmDeleteModal" tabindex="-1">
      <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
          <div class="modal-header" style="background-color: #77DD77;">
            <h1 class="modal-title fs-5" id="confirmDeleteModalLabel">Rolle löschen?</h1>
          </div>
          <div class="modal-body">
            Die Rolle und ihre Berechtigungen wird endgültig gelöscht und kann nicht wieder hergestellt werden!
            <input type="hidden" id="data-item-id-to-delet">
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">
              Abbrechen
            </button>
            <button type="button" id="delete-btn" class="btn btn-danger" onclick="deleteAction()" data-bs-dismiss="modal">
              Löschen
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Hidden form so we can submit the delete -->
    <form id="deleteForm" method="post" style="display: none;">
        ${csrfHiddenInput}
        <input type="hidden" name="roleId" id="roleIdInput">
    </form>

    <!-- add an item -->
    <form action="/roles/new" method="get">
        <button class="btn btn-outline-primary bi-plus-circle" type="submit"> Rolle hinzufügen</button>
    </form>

    <br/>

    @template.components.display-statusmessage(successMessage, errorMessage)

    <script>

        var deleteModal = document.getElementById('confirmDeleteModal');

        // save the selectet id inside the modal so we have acces to upon delete confirm
        deleteModal.addEventListener('show.bs.modal', function (event) {
              var button = event.relatedTarget; // Button that triggered the modal
              var itemId = button.getAttribute('data-item-id');

              console.log("Item clicked:", itemId);

              // put ID into a hidden field so wec can later on have access to it
              deleteModal.querySelector('.modal-body #data-item-id-to-delet').value = itemId;
        });


        <!-- submit a post action to controller to delete the item -->
        async function deleteAction() {
            const itemId = document.getElementById('data-item-id-to-delet').value;
            document.getElementById('deleteForm').action = '/roles/delete/' + itemId;
            document.getElementById('deleteForm').submit();
        }

    </script>

`)



