import { initSaveAsExcelButtonClientside } from "/js/excel-export/excel-export-init.js";
import { createSourceSystemMark } from "/js/component/source-system-mark.js";

let transferToChoice, transferFromChoice, transferFromSelect, transferToSelect, transferResponsibilityModal;

const token = document.getElementsByName("_csrf")[0].getAttribute("content");
const SELECTABLE_ENTITIES = '#entityTable .entity-checkbox:not(:disabled)';
const CHECKED_ENTITIES = '#entityTable .entity-checkbox:checked';

const defaultClassName = {
    table: 'table table-striped',
    search: "form-control",
    header: "d-flex justify-content-end"
};

document.addEventListener("DOMContentLoaded", function(event) {
    pageLoaded();
    buttonHandler();
});

async function transferResponsibility() {
    const transferFrom = transferFromSelect.value;
    const transferTo = transferToSelect.value;

    const checkedBoxes = Array.from(document.querySelectorAll(CHECKED_ENTITIES));
    const idsForRole = (role) => checkedBoxes
        .filter(checkbox => checkbox.dataset.role === role)
        .map(checkbox => Number(checkbox.dataset.id));

    // Oversight responsibility is its own field on the asset, so it must be sent as its own list
    const payload = {
        "transferFrom": transferFrom,
        "transferTo": transferTo,
        "relatableIds": idsForRole('responsible'),
        "oversightAssetIds": idsForRole('oversight')
    };

    let skipped;
    try {
        const response = await postData(`/rest/admin/transfer/responsibilities`, payload);
        if (!response.ok) {
            throw new Error(`${response.status} ${response.statusText}`);
        }
        skipped = await response.json();
    } catch (error) {
        console.error(error);
        toastService.error("Ansvaret kunne ikke overføres");
        return;
    }

    document.querySelector('#transferResponsibilityModal .btn-close').click();
    if (skipped.length) {
        await showSkipped(skipped, checkedBoxes);
        location.reload();
        return;
    }
    toastService.info("Ansvaret er overført");
    setTimeout(() => {
        location.reload();
    }, 1000);
}

function showSkipped(skipped, checkedBoxes) {
    const list = document.createElement('ul');
    list.className = 'text-start';
    skipped.forEach(item => {
        const entry = document.createElement('li');
        entry.textContent = `${nameOfChecked(item, checkedBoxes)}: ${item.maintainedBy ? systemOwnersMaintainedTitle(item.maintainedBy) : 'Kunne ikke overføres'}`;
        list.appendChild(entry);
    });
    return Swal.fire({ icon: 'warning', title: 'Ikke alt blev overført', html: list });
}

function nameOfChecked(item, checkedBoxes) {
    const checkbox = checkedBoxes.find(box => box.dataset.role === item.role && Number(box.dataset.id) === item.id);
    return checkbox?.labels[0]?.textContent ?? item.id;
}

function systemOwnersMaintainedTitle(systemName) {
    return `Systemejer vedligeholdes i ${systemName} – rettes dér`;
}

function initModalWithDefaultTransferFrom(elem) {
    let uuid = elem.dataset.uuid;
    let name = elem.dataset.name;
    transferFromChoice.setChoices([{
        label: choiceLabel(name),
        value: uuid,
        selected: true
    }]);
    var transferResponsibilityBootstrapModal = new bootstrap.Modal(transferResponsibilityModal);
    transferFromChoice.disable();

    updateEntityListForTransferFrom(uuid);

    transferResponsibilityBootstrapModal.show();
}

// Fetches everything the chosen transferFrom user is actually responsible for and rebuilds the checkbox list
function updateEntityListForTransferFrom(uuid) {
    if (!uuid) {
        buildEntityList([], []);
        return;
    }

    Promise.all([
        fetch(`/rest/admin/responsibilities/${uuid}`).then(response => response.json()),
        fetch(`/rest/admin/responsibilities/${uuid}/oversight`).then(response => response.json())
    ])
        .then(([items, oversightItems]) => buildEntityList(items, oversightItems))
        .catch(error => toastService.error(error));
}

// Renders one collapsible group per entity type plus one for oversight responsibility. All checked by default.
function buildEntityList(items, oversightItems) {
    const container = document.getElementById('entityTable');
    container.replaceChildren();

    if (!items.length && !oversightItems.length) {
        const empty = document.createElement('p');
        empty.className = 'text-muted mb-0';
        empty.textContent = 'Brugeren er ikke ansvarlig for noget';
        container.appendChild(empty);
        updateSelectedEntityCount();
        return;
    }

    const groups = new Map();
    items.forEach(item => {
        if (!groups.has(item.type)) {
            groups.set(item.type, []);
        }
        groups.get(item.type).push(item);
    });

    let groupIndex = 0;
    groups.forEach((groupItems) => {
        groupIndex++;
        const title = `${groupItems[0].typeMessage} (${groupItems.length})`;
        container.appendChild(createEntityGroup(`entityGroup${groupIndex}`, title, groupItems, 'responsible'));
    });

    if (oversightItems.length) {
        const title = `Tilsynsansvarlig (${oversightItems.length})`;
        container.appendChild(createEntityGroup('entityGroupOversight', title, oversightItems, 'oversight'));
    }

    updateSelectedEntityCount();
}

function createEntityGroup(groupId, title, groupItems, role) {
    const groupWrapper = document.createElement('div');
    groupWrapper.className = 'mb-2';

    const groupToggle = document.createElement('a');
    groupToggle.className = 'd-block fw-bold text-decoration-none';
    groupToggle.href = `#${groupId}`;
    groupToggle.dataset.bsToggle = 'collapse';
    groupToggle.setAttribute('role', 'button');
    groupToggle.setAttribute('aria-expanded', 'true');
    groupToggle.setAttribute('aria-controls', groupId);
    groupToggle.textContent = title;
    groupWrapper.appendChild(groupToggle);

    const groupBody = document.createElement('div');
    groupBody.className = 'collapse show ps-3';
    groupBody.id = groupId;

    groupItems.forEach(item => {
        const checkboxId = `entity-${role}-${item.type}-${item.id}`;

        const formCheck = document.createElement('div');
        formCheck.className = 'form-check';

        const checkbox = document.createElement('input');
        checkbox.className = 'form-check-input entity-checkbox';
        checkbox.type = 'checkbox';
        checkbox.id = checkboxId;
        checkbox.dataset.id = item.id;
        checkbox.dataset.role = role;
        checkbox.checked = !item.maintainedBy;
        checkbox.disabled = !!item.maintainedBy;

        const label = document.createElement('label');
        label.className = 'form-check-label';
        label.htmlFor = checkboxId;
        label.textContent = item.name;
        if (item.maintainedBy) {
            const mark = createSourceSystemMark(item.maintainedBy.name, item.maintainedBy.iconPath, systemOwnersMaintainedTitle(item.maintainedBy.name));
            mark.classList.add('ms-1');
            label.appendChild(mark);
        }

        formCheck.append(checkbox, label);
        groupBody.appendChild(formCheck);
    });

    groupWrapper.appendChild(groupBody);
    return groupWrapper;
}

function setAllEntitiesChecked(checked) {
    document.querySelectorAll(SELECTABLE_ENTITIES).forEach(checkbox => checkbox.checked = checked);
    updateSelectedEntityCount();
}

function updateSelectedEntityCount() {
    const total = document.querySelectorAll(SELECTABLE_ENTITIES).length;
    const checked = document.querySelectorAll(CHECKED_ENTITIES).length;

    const countLabel = document.getElementById('selectedEntityCount');
    if (countLabel) {
        countLabel.textContent = `${checked} af ${total} valgt`;
    }

    const transferButtonCount = document.getElementById('transferButtonCount');
    if (transferButtonCount) {
        transferButtonCount.textContent = checked;
    }

    const toggleAllButton = document.getElementById('toggleAllEntities');
    if (toggleAllButton) {
        toggleAllButton.textContent = checked === total && total > 0 ? 'Fravælg alle' : 'Vælg alle';
    }
}

function pageLoaded() {

    transferFromSelect = document.getElementById('transferFrom');
    if(transferFromSelect !== null) {
        transferFromChoice = choiceService.initUserSelect('transferFrom', false, true);
        transferFromSelect.addEventListener('change', (event) => updateEntityListForTransferFrom(event.detail.value));
    }
    transferToSelect = document.getElementById('transferTo');
    if(transferToSelect !== null) {
        transferToChoice = choiceService.initUserSelect('transferTo', false);
    }

    transferResponsibilityModal = document.getElementById('transferResponsibilityModal');
    transferResponsibilityModal?.addEventListener('hidden.bs.modal', function () {
        transferFromChoice.removeActiveItems();
        transferToChoice.removeActiveItems();
        transferFromChoice.enable();
    });

    new gridjs.Grid({
        className: defaultClassName,
        sort: {
            enabled: true,
            multiColumn: false
        },
        columns: [
            {
                id: "uuid",
                name: "Uuid",
                hidden: true
            },
            {
                id: "name",
                name: "Navn"
            },
            {
                id: "userId",
                name: "Brugernavn"
            },
            {
                id: "responsibleFor",
                name: "Ansvarlig for",
                sort: 0,
                formatter: (cell, row) => {
                    let htmlResponsibleFor = '<ul>';
                    row.cells[3].data.forEach(responsibleFor => {
                        let url = "";
                        switch (responsibleFor.type) {
                            case "SUPPLIER":
                                url = `/suppliers/${responsibleFor.id}`;
                                break;
                            case "CONTACT":
                                url = `/contacts/${responsibleFor.id}`;
                                break;
                            case "TASK":
                                url = `/tasks/${responsibleFor.id}`;
                                break;
                            case "DOCUMENT":
                                url = `/documents/${responsibleFor.id}`;
                                break;
                            case "REGISTER":
                                url = `/registers/${responsibleFor.id}`;
                                break;
                            case "ASSET":
                                url = `/assets/${responsibleFor.id}`;
                                break;
                            case "THREAT_ASSESSMENT":
                                url = `/risks/${responsibleFor.id}`;
                                break;
                            case "STANDARD_SECTION":
                                url = `/standards/supporting/${responsibleFor.id}`;
                                break;
                            default:
                                url = "#"; // Fallback link, hvis typen ikke er genkendt
                                break;
                        }
                        htmlResponsibleFor += `<li>${sectionLink(url, `${responsibleFor.typeMessage}: ${responsibleFor.name}`)}</li>`;
                    });
                    htmlResponsibleFor += "</ul>";
                    return gridjs.html(htmlResponsibleFor);
                }
            },
            {
                id: "actions",
                name: "Handlinger",
                sort: 0,
                width: '90px',
                formatter: (cell, row) => {
                    const uuid = row.cells[0]['data'];
                    const name = row.cells[1]['data'];
                    const transferButton = `<button type="button" title="Overfør ansvar" class="btn btn-icon btn-xs me-1 modalInitButton" data-name="${escapeHtml(name)}" data-uuid="${uuid}"><i class="ti-angle-double-right fs-5"></i></button>`;
                    return gridjs.html(transferButton);
                }
            }
        ],
        data: data,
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
    }).render(document.getElementById("inactiveUsersDatatable"));

    initSaveAsExcelButtonClientside('inactiveUsersDatatable', 'user', 'users/inactive', 'Inaktive_ansvarlige', () => {
        // data variable is available from Thymeleaf
        return data.map(item => ({
            id: item.uuid,
            name: item.name
        }));
    });
}

function buttonHandler() {
    document.addEventListener('click', (event) => {
        if (event.target.closest('.toggleAllEntities')) {
            const total = document.querySelectorAll(SELECTABLE_ENTITIES).length;
            const checked = document.querySelectorAll(CHECKED_ENTITIES).length;
            setAllEntitiesChecked(!(checked === total && total > 0));
        }

        if (event.target.closest('.transferButton')) {
            transferResponsibility();
        }

        const modalInitButton = event.target.closest('.modalInitButton');
        if (modalInitButton) {
            initModalWithDefaultTransferFrom(modalInitButton);
        }
    });

    document.addEventListener('change', (event) => {
        if (event.target.classList.contains('entity-checkbox')) {
            updateSelectedEntityCount();
        }
    });
}
