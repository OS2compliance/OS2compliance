import { choiceService } from "../choice-service.js";

export class CreateThreatAssessmentService {

    init() {
        this.modalContainer = document.getElementById('createModal');
        this.lockedToAsset = this.modalContainer.dataset.preselectedAsset !== undefined;

        this.initRegisterSelect()
        this.initAssetSelect()
        this.initSupplierSelect();
        this.initResponsibleSelects()

        this.initTypeSelect()
        this.initRegisterResponsible()

        this.initSendEmail()

        this.initPresentSelect()

        const catalogSelect = this.getScopedElementById('threatCatalogSelect');
        initSelect(catalogSelect, 'form-control', {searchChoices: true});

        this.initSocietyCheck()

        initFormValidationForForm("createRiskModal",
            () => {
                return this.validateEntitySelection() &&
                    this.validateChoicesAndCheckboxesRisk(this.userChoicesSelect, this.ouChoicesSelect) && validateInputFieldLength("name", 255);
            });

        globalThis.formReset = formReset;
    }

    initTypeSelect() {
        if (this.lockedToAsset) {
            this.lockToAsset();
            return;
        }

        this.typeChanged(this.getScopedElementById("threatAssessmentType").value);
        const element = this.getScopedElementById('threatAssessmentType')
        element.addEventListener('change', () => {
            this.typeChanged(element.value);
        });
    }

    initSocietyCheck() {
        let societyCheckbox = this.getScopedElementById("society");
        let authenticityCheckbox = this.getScopedElementById("authenticity");
        let authenticitySection = this.getScopedElementById("authenticitySection");
        societyCheckbox.addEventListener('change', () => {
            if (societyCheckbox.checked) {
                // show authenticity checkbox
                authenticitySection.hidden = false;
            } else {
                // hide authenticity checkbox and reset
                authenticitySection.hidden = true;
                authenticityCheckbox.checked = false;
            }
        });
    }

    initRegisterSelect() {
        const registerSelect = this.getScopedElementById('registerSelect');
        this.registerChoicesSelect = initRegisterSelect(registerSelect);
    }

    initAssetSelect() {
        const assetSelect = this.getScopedElementById('assetSelect');
        if (this.lockedToAsset) {
            this.assetChoicesSelect = initSelect(assetSelect, 'form-control', { readOnly: true });
            return;
        }

        this.assetChoicesSelect = initAssetSelectRisk(assetSelect);
        this.assetChoicesSelect.passedElement.element.addEventListener('change', () => {
            this.clearAssetValidationError();
            this.loadAssetSection();
        });
    }

    initSupplierSelect() {
        const supplierSelect = this.getScopedElementById('supplierSelect');
        this.supplierChoicesSelect = initSupplierSelectRisk(supplierSelect);
        this.supplierChoicesSelect.passedElement.element.addEventListener('change', () => {
            this.clearSupplierValidationError();
            loadSupplierResponsible(supplierSelect, this.userChoicesSelect);
        });
    }

    initResponsibleSelects() {
        this.userChoicesSelect = choiceService.initUserSelect("createRiskUserSelect");
        this.ouChoicesSelect = choiceService.initOUSelect("createRiskOuSelect");
        choiceService.bindOuToUser(this.userChoicesSelect, this.ouChoicesSelect);
    }

    initSendEmail() {
        this.getScopedElementById('sendEmailcheckbox').addEventListener('change', (event) => {
            this.sendEmailChanged(event.target.checked);
        });
    }

    initRegisterResponsible() {
        let selectedRegisterElement = this.getScopedElementById("registerSelect");
        this.registerChoicesSelect.passedElement.element.addEventListener('change', () => {
            this.clearRegisterValidationError();
            loadRegisterResponsible(selectedRegisterElement, this.userChoicesSelect);
        });
    }

    initPresentSelect() {
        const presentSelect = this.getScopedElementById('presentAtMeetingSelect');
        if (presentSelect !== null) {
            choiceService.initUserSelect('presentAtMeetingSelect', true, true);
        }
    }

    lockToAsset() {
        this.getScopedElementById("threatAssessmentTypeRow").hidden = true;
        this.getScopedElementById("threatAssessmentType").value = "ASSET";
        this.showRowsForType("ASSET");
        this.modalContainer.addEventListener('show.bs.modal', () => this.loadAssetSection());
    }

    typeChanged(selectedType) {
        this.showRowsForType(selectedType);
        this.registerChoicesSelect.removeActiveItems();
        this.assetChoicesSelect.removeActiveItems();
        this.supplierChoicesSelect.removeActiveItems();
    }

    showRowsForType(selectedType) {
        const rows = {
            ASSET: "assetSelectRow",
            REGISTER: "registerSelectRow",
            SUPPLIER: "supplierSelectRow"
        }

        for (const [type, rowId] of Object.entries(rows)) {
            this.getScopedElementById(rowId).style.display = type === selectedType ? '' : 'none';
        }

        this.getScopedElementById("inheritRow").style.display = 'none';
        this.selectedType = selectedType;
    }


    clearRegisterValidationError() {
        this.getScopedElementById("registerSelect").parentElement.classList.remove('is-invalid');
        this.getScopedElementById("registerError").classList.remove('show');
    }

    clearAssetValidationError() {
        this.getScopedElementById("assetSelect").parentElement.classList.remove('is-invalid');
        this.getScopedElementById("assetError").classList.remove('show');
    }

    clearSupplierValidationError() {
        this.getScopedElementById("supplierSelect").parentElement.classList.remove('is-invalid');
        this.getScopedElementById("supplierError").classList.remove('show');
    }

    validateEntitySelection() {
        const config = {
            ASSET:    { select: "assetSelect",    error: "assetError",    clear: () => this.clearAssetValidationError() },
            REGISTER: { select: "registerSelect", error: "registerError", clear: () => this.clearRegisterValidationError() },
            SUPPLIER: { select: "supplierSelect", error: "supplierError", clear: () => this.clearSupplierValidationError() },
        };

        const entry = config[this.selectedType];
        if (!entry) {
            // Anything that isn't mapped falls through as true immediately
            return true;
        }

        const select = this.getScopedElementById(entry.select);
        const isSelected = select.value !== "";

        if (isSelected) {
            entry.clear()
        } else {
            select.parentElement.classList.add('is-invalid');
            this.getScopedElementById(entry.error).classList.add('show');
        }

        return isSelected;
    };

    validateChoicesAndCheckboxesRisk(...choiceList) {
        let result = true;
        for (const element of choiceList) {
            if (!checkInputField(element)) {
                result = false;
            }
        }
        let registered = this.getScopedElementById("registered");
        let organisation = this.getScopedElementById("organisation");
        let society = this.getScopedElementById("society");
        if (!registered.checked && !organisation.checked && !society.checked) {
            registered.classList.add('is-invalid');
            organisation.classList.add('is-invalid');
            this.getScopedElementById("checkboxError").classList.add('show');
            result = false;
        } else {
            registered.classList.remove('is-invalid');
            organisation.classList.remove('is-invalid');
            this.getScopedElementById("checkboxError").classList.remove('show');
        }
        return result;
    }

    loadAssetSection() {
        const selectedAsset = this.getScopedElementById("assetSelect").value;
        fetch(`/rest/risks/asset?assetIds=${selectedAsset}`)
            .then(response => response.json()
                .then(data => {
                    let user = data.users?.users[0];
                    if (user) {
                        choiceService.setSelected(this.userChoicesSelect, user.uuid, choiceService.userLabel(user));
                    } else {
                        this.userChoicesSelect.removeActiveItems();
                    }

                    if (data.elementName) {
                        this.getScopedElementById('name').value = data.elementName;
                    } else {
                        this.getScopedElementById('name').value = "";
                    }

                    // set text in table
                    this.getScopedElementById("RF").innerHTML = data.rf === 0 ? "" : data.rf;
                    this.getScopedElementById("OF").innerHTML = data.of === 0 ? "" : data.of;
                    this.getScopedElementById("SF").innerHTML = data.sf === 0 ? "" : data.sf;
                    this.getScopedElementById("RI").innerHTML = data.ri === 0 ? "" : data.ri;
                    this.getScopedElementById("OI").innerHTML = data.oi === 0 ? "" : data.oi;
                    this.getScopedElementById("SI").innerHTML = data.si === 0 ? "" : data.si;
                    this.getScopedElementById("RT").innerHTML = data.rt === 0 ? "" : data.rt;
                    this.getScopedElementById("OT").innerHTML = data.ot === 0 ? "" : data.ot;
                    this.getScopedElementById("ST").innerHTML = data.st === 0 ? "" : data.st;
                    this.getScopedElementById("SA").innerHTML = data.sa === 0 ? "" : data.sa;

                    this.getScopedElementById("inheritRow").style.display = '';
                }))
            .catch(error => toastService.error(error));
    }

    sendEmailChanged(checked) {
        this.getScopedElementById('sendEmail').value = checked;
    }

    getScopedElementById(id) {
        return this.modalContainer.querySelector(`#${id}`);
    }
}

export function initRegisterSelect(registerSelectElement) {
    const registerChoices = initSelect(registerSelectElement);
    registerSelectElement.addEventListener("search",
        function (event) {
            updateTypeSelect(registerChoices, event.detail.value, "REGISTER");
        },
        false,
    );
    return registerChoices;
}

export function initAssetSelectRisk(assetSelectElement) {
    const assetChoices = initSelect(assetSelectElement);
    updateTypeSelect(assetChoices, "", "ASSET");
    assetSelectElement.addEventListener("search",
        function (event) {
            updateTypeSelect(assetChoices, event.detail.value, "ASSET");
        },
        false,
    );
    return assetChoices;
}

export function initSupplierSelectRisk(supplierSelectElement) {
    const supplierChoices = initSelect(supplierSelectElement);
    supplierSelectElement.addEventListener("search",
        function (event) {
            updateTypeSelect(supplierChoices, event.detail.value, "SUPPLIER");
        },
        false,
    );
    return supplierChoices;
}

function loadRegisterResponsible(selectedRegisterElement, userChoicesSelect) {
    loadResponsible(`/rest/risks/register?registerId=${selectedRegisterElement.value}`, userChoicesSelect);
}

function loadSupplierResponsible(selectedSupplierElement, userChoicesSelect) {
    loadResponsible(`/rest/risks/supplier?supplierId=${selectedSupplierElement.value}`, userChoicesSelect);
}

function loadResponsible(url, userChoicesSelect) {
    fetch(url)
        .then(response => response.json())
        .then(data => {
            const user = data.users[0];
            if (user) {
                choiceService.setSelected(userChoicesSelect, user.uuid, choiceService.userLabel(user));
            } else {
                userChoicesSelect.removeActiveItems();
            }
            document.getElementById('name').value = data.elementName || "";
        })
        .catch(error => toastService.error(error));
}

function updateTypeSelect(choices, search, types) {
    fetch(`/rest/relatable/autocomplete?types=${types}&search=${search}`)
        .then(response => response.json()
            .then(data => {
                choices.setChoices(data.content.map(reg => {
                    return {
                        id: reg.id,
                        name: choiceLabel(truncateString(reg.typeMessage + ": " + reg.name, 60))
                    }
                }), 'id', 'name', true);
            }))
        .catch(error => toastService.error(error));
}

function formReset() {
    const form = document.querySelector('form');
    form.reset();
}