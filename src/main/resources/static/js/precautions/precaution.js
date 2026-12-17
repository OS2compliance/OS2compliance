import { initSaveAsExcelButtonClientside } from "/js/excel-export/excel-export-init.js";
const precaution = new PrecautionService();

let editDialog;
let token = document.getElementsByName("_csrf")[0].getAttribute("content");

document.addEventListener("DOMContentLoaded", function (event) {
    initGrid()
});

function initGrid() {
    // risikoskemaets foranstaltnings-chips linker hertil med et id, så vis kun den ene
    const focusId = new URLSearchParams(window.location.search).get('precautionId');
    const focused = focusId ? data.filter(p => String(p.id) === focusId) : [];
    const gridData = focused.length ? focused : data;
    if (focused.length) {
        document.getElementById('precautionsShowAll')?.classList.remove('d-none');
    }

    fetch(formUrl)
        .then(response => response.text()
            .then(data => document.getElementById('createPrecautionDialog').innerHTML = data))
        .catch(error => toastService.error(error));

    const defaultClassName = {
        table: 'table table-striped',
        search: "form-control",
        header: "d-flex justify-content-end"
    };

    new gridjs.Grid({
        className: defaultClassName,
        sort: {
            enabled: true,
            multiColumn: false
        },
        columns: [
            {
                id: "id",
                name: "ID",
                hidden: true
            },
            {
                id: "name",
                name: "Foranstaltning"
            },
            {
                id: "description",
                hidden: hiddenColumnIds.includes("description"),
                name: "Beskrivelse"
            },
            {
                id: "assets",
                hidden: hiddenColumnIds.includes("assets"),
                name: "Aktiver",
                sort: 0,
                formatter: (cell, row) => {
                    const id = row.cells[0]['data'];
                    const relatedAssets = assetRelations.filter((relation) => relation.precautionId == id);
                    var html = '<ul>'
                    for (const relation of relatedAssets) {
                        html += '<li>' + sectionLink('/assets/' + relation.assetId, relation.assetName) + '</li>'
                    }
                    html += '</ul>'
                    return gridjs.html(html);
                }
            },
            {
                id: "actions",
                name: "Handlinger",
                sort: 0,
                width: '90px',
                formatter: (cell, row) => {
                    const id = row.cells[0]['data'];
                    const name = row.cells[1]['data'];
                    const editButton = `<button type="button" class="btn btn-icon btn-outline-light btn-xs me-1 btn-precaution-edit" data-id="${id}"><i class="pli-pencil fs-5"></i></button>`;
                    const deleteButton = `<button type="button" class="btn btn-icon btn-outline-light btn-xs me-1 btn-precaution-delete" data-id="${id}" data-name="${escapeHtml(name)}"><i class="pli-trash fs-5"></i></button>`;
                    return gridjs.html(editButton + deleteButton);
                }
            }
        ],
        data: gridData,
        language: {
            'noRecordsFound': "Ingen data fundet",
            'search': {
                'placeholder': 'Søg'
            },
            'pagination': {
                'previous': 'Forrige',
                'next': 'Næste',
                'showing': 'Viser',
                'results': 'Opgaver',
                'of': 'af',
                'to': 'til',
                'navigate': (page, pages) => `Side ${page} af ${pages}`,
                'page': (page) => `Side ${page}`
            }
        }
    }).render(document.getElementById("precautionsDatatable"));

    document.getElementById("precautionsDatatable").addEventListener("click", (e) => {
        const editBtn = e.target?.closest("button.btn-precaution-edit");
        const deleteBtn = e.target?.closest("button.btn-precaution-delete");
        if (editBtn) {
            precaution.editPrecaution(editBtn.dataset.id);
        }
        if (deleteBtn) {
            precaution.deletePrecaution(deleteBtn.dataset.id, deleteBtn.dataset.name);
        }
    });

    initSaveAsExcelButtonClientside('precautionsDatatable', 'precaution', 'precautions', 'Foranstaltninger', () => {
        return gridData.map(item => ({
            id: String(item.id),
            name: item.name
        }));
    });
}

function PrecautionService() {

    this.deletePrecaution = function (identifier, name) {
        Swal.fire({
            text: `Er du sikker på du vil slette foranstaltningen '${name}'?`,
            icon: 'warning',
            showCancelButton: true,
            confirmButtonColor: '#03a9f4',
            cancelButtonColor: '#df5645',
            confirmButtonText: 'Ja',
            cancelButtonText: 'Nej'
        }).then((result) => {
            if (result.isConfirmed) {
                fetch(`${restUrl}/${identifier}`,
                    {method: "DELETE", headers: {'Content-Type': 'application/json', 'X-CSRF-TOKEN': token}})
                    .then(response => location.reload())
                    .catch(error => toastService.error(error));
            }
        });
    }

    this.editPrecaution = function (identifier) {
        fetch(`${formUrl}?id=${identifier}`)
            .then(response => response.text()
                .then(data => {
                    let dialog = document.getElementById('editPrecautionDialog');
                    dialog.innerHTML = data;
                    editDialog = new bootstrap.Modal(document.getElementById('editPrecautionDialog'));
                    editDialog.show();
                }))
            .catch(error => toastService.error(error));
    }

}
