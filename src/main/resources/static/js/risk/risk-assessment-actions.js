import {initRegisterSelect, initAssetSelectRisk, initSupplierSelectRisk} from "./createThreatAssessmentService.js";
import { choiceService } from "../choice-service.js";

export function deleteRiskAssessment(riskId, name, onDeleted) {
    Swal.fire({
        text: `Er du sikker på du vil slette "${name}"?\nReferencer til og fra risikovurderingen slettes også.`,
        icon: 'warning',
        showCancelButton: true,
        confirmButtonColor: '#03a9f4',
        cancelButtonColor: '#df5645',
        confirmButtonText: 'Ja',
        cancelButtonText: 'Nej'
    }).then((result) => {
        if (result.isConfirmed) {
            fetch(`${deleteUrl}${riskId}`, {method: 'DELETE', headers: {'X-CSRF-TOKEN': token}})
                .then(response => {
                    if (!response.ok) {
                        throw new Error('Risikovurderingen kunne ikke slettes');
                    }
                    onDeleted();
                })
                .catch(error => toastService.error(error.message));
        }
    })
}

export function EditRiskService({returnToView = false} = {}) {
    this.getScopedElementById = function (id) {
        return this.modalContainer.querySelector(`#${id}`);
    }

    this.showEditDialog = function (threatAssessmentId) {
        const container = document.getElementById('editAssessmentContainer');
        fetch(`${baseUrl}${threatAssessmentId}/edit`)
            .then(response => {
                if (!response.ok) {
                    throw new Error('Indholdet kunne ikke hentes');
                }
                return response.text();
            })
            .then(data => {
                container.innerHTML = data;
                this.onShown();
            })
            .catch(error => toastService.error(error.message));
    }

    this.onShown = function () {
        this.modalContainer = document.getElementById('editModal');
        this.initTypeSelect();

        if (returnToView) {
            const returnToViewInput = document.createElement('input');
            returnToViewInput.type = 'hidden';
            returnToViewInput.name = 'returnToView';
            returnToViewInput.value = 'true';
            this.getScopedElementById('editRiskModalForm').appendChild(returnToViewInput);
        }

        const presentSelect = this.getScopedElementById('editPresentAtMeetingSelect');
        if (presentSelect !== null) {
            this.presentSelect = choiceService.initUserSelect('editPresentAtMeetingSelect', true, true);
        }

        this.userChoicesSelect = choiceService.initUserSelect("editUserSelect");
        this.ouChoicesSelect = choiceService.initOUSelect("editOuSelect");
        choiceService.bindOuToUser(this.userChoicesSelect, this.ouChoicesSelect);

        initFormValidationForForm("editRiskModalForm", () => this.validate());

        const copyAssetSelect = this.getScopedElementById('copyAssetSelect');
        if (copyAssetSelect !== null) {
            this.copyAssetChoicesSelect = initAssetSelectRisk(copyAssetSelect);
        }

        const editAssetSelect = this.getScopedElementById('editAssetSelect');
        if (editAssetSelect !== null) {
            this.editAssetChoicesSelect = initAssetSelectRisk(editAssetSelect);
            if (this.editAssetChoicesSelect?.passedElement?.element) {
                this.editAssetChoicesSelect.passedElement.element.addEventListener('change', () => {
                    this.loadAssetSection();
                });
            }
        }

        const editRegisterSelect = this.getScopedElementById('editRegisterSelect');
        if (editRegisterSelect !== null) {
            this.editRegisterChoicesSelect = initRegisterSelect(editRegisterSelect);
        }

        const editSupplierSelect = this.getScopedElementById('editSupplierSelect');
        if (editSupplierSelect !== null) {
            this.editSupplierChoicesSelect = initSupplierSelectRisk(editSupplierSelect);
        }

        const catalogSelect = this.getScopedElementById('editThreatCatalogSelect');
        initSelectWithConfirmation(catalogSelect, 'form-control', {searchChoices: true});

        this.editAssessmentModal = new bootstrap.Modal(this.modalContainer);
        this.editAssessmentModal.show();
    }

    this.loadAssetSection = function() {
        const selectedAsset = this.getScopedElementById("editAssetSelect").value;

        if (!selectedAsset) {
            return;
        }

        fetch(`/rest/risks/asset?assetIds=${selectedAsset}`)
            .then(response => response.json()
                .then(data => {
                    if (data.elementName) {
                        this.getScopedElementById('editName').value = data.elementName;
                    }

                    let user = data.users?.users[0];
                    if (user) {
                        choiceService.setSelected(this.userChoicesSelect, user.uuid, choiceService.userLabel(user));
                    }
                }))
            .catch(error => toastService.error(error));
    }

    this.typeChanged = function(selectedType, clearTitle = true) {
        // skopet til #editModal: den eksterne redigeringsmodal bruger samme id'er og ligger før denne i DOM'en
        const registerRow = document.getElementById("editRegisterSelectRow");
        const assetRow = document.getElementById("editAssetSelectRow");
        const supplierRow = document.getElementById("editSupplierSelectRow");
        const titleRow = document.getElementById("editTitleRow");
        const titleValue = document.getElementById("editName");

        if (selectedType === 'ASSET') {
            if (registerRow) {
                registerRow.style.display = 'none';
            }
            if (titleRow) {
                titleRow.style.display = '';
                if (titleValue && clearTitle) {
                    titleValue.value = '';
                }
            }
            if (assetRow) {
                assetRow.style.display = '';
            }
            if (supplierRow) {
                supplierRow.style.display = 'none';
            }

            if (this.editRegisterChoicesSelect) {
                this.editRegisterChoicesSelect.removeActiveItems();
                this.editRegisterChoicesSelect.passedElement.element.removeAttribute('required');
            }

            if (this.editSupplierChoicesSelect) {
                this.editSupplierChoicesSelect.removeActiveItems();
                this.editSupplierChoicesSelect.passedElement.element.removeAttribute('required');
            }

            if (this.editAssetChoicesSelect) {
                this.editAssetChoicesSelect.passedElement.element.setAttribute('required', 'required');
            }

        } else if (selectedType === 'REGISTER') {
            if (registerRow) {
                registerRow.style.display = '';
            }
            if (supplierRow) {
                supplierRow.style.display = 'none';
            }
            if (assetRow) {
                assetRow.style.display = 'none';
            }
            if (titleRow) {
                titleRow.style.display = '';
                if (titleValue && clearTitle) {
                    titleValue.value = '';
                }
            }

            if (this.editRegisterChoicesSelect) {
                this.editRegisterChoicesSelect.passedElement.element.setAttribute('required', 'required');
            }

            if (this.editAssetChoicesSelect) {
                this.editAssetChoicesSelect.removeActiveItems();
                this.editAssetChoicesSelect.passedElement.element.removeAttribute('required');
            }

            if (this.editSupplierChoicesSelect) {
                this.editSupplierChoicesSelect.removeActiveItems();
                this.editSupplierChoicesSelect.passedElement.element.removeAttribute('required');
            }

        } else if (selectedType === 'SUPPLIER') {
            if (registerRow) {
                registerRow.style.display = 'none';
            }
            if (assetRow) {
                assetRow.style.display = 'none';
            }
            if (supplierRow) {
                supplierRow.style.display = '';
            }
            if (titleRow) {
                titleRow.style.display = '';
                if (titleValue) {
                    titleValue.value = '';
                }
            }

            if (this.editSupplierChoicesSelect) {
                this.editSupplierChoicesSelect.passedElement.element.setAttribute('required', 'required');
            }

            if (this.editAssetChoicesSelect) {
                this.editAssetChoicesSelect.removeActiveItems();
                this.editAssetChoicesSelect.passedElement.element.removeAttribute('required');
            }

            if (this.editRegisterChoicesSelect) {
                this.editRegisterChoicesSelect.removeActiveItems();
                this.editRegisterChoicesSelect.passedElement.element.removeAttribute('required');
            }

        } else {
            if (titleRow) {
                titleRow.style.display = '';
            }
            if (registerRow) {
                registerRow.style.display = 'none';
            }
            if (assetRow) {
                assetRow.style.display = 'none';
            }
            if (supplierRow) {
                supplierRow.style.display = 'none';
            }

            if (this.editAssetChoicesSelect) {
                this.editAssetChoicesSelect.removeActiveItems();
                this.editAssetChoicesSelect.passedElement.element.removeAttribute('required');
            }
            if (this.editRegisterChoicesSelect) {
                this.editRegisterChoicesSelect.removeActiveItems();
                this.editRegisterChoicesSelect.passedElement.element.removeAttribute('required');
            }
            if (this.editSupplierChoicesSelect) {
                this.editSupplierChoicesSelect.removeActiveItems();
                this.editSupplierChoicesSelect.passedElement.element.removeAttribute('required');
            }
        }
    }

    this.initTypeSelect = function() {
        let threatAssessmentTypeElement = this.getScopedElementById("editThreatAssessmentType");
        if (threatAssessmentTypeElement) {
            // ryd ikke titlen ved åbning - kun når brugeren reelt skifter type
            this.typeChanged(threatAssessmentTypeElement.value, false);
            threatAssessmentTypeElement.addEventListener('change', () => {
                this.typeChanged(threatAssessmentTypeElement.value);
            });
        }
    }

    this.validate = function () {
        let result = validateChoices(this.userChoicesSelect, this.ouChoicesSelect);
        let isAssetTypeSelected = document.getElementById('editThreatAssessmentType').value === 'ASSET'
        if (this.copyAssetChoicesSelect != null && isAssetTypeSelected) {
            result &&= checkInputField(this.copyAssetChoicesSelect, true);
        }
        return result && validateInputFieldLength("editName", 255);
    }
}

export function CopyRiskService() {
    this.getScopedElementById = function (id) {
        return this.modalContainer.querySelector(`#${id}`);
    }

    this.showCopyDialog = function (threatAssessmentId) {
        const container = document.getElementById('copyAssessmentContainer');
        fetch(`${baseUrl}${threatAssessmentId}/copy`)
            .then(response => {
                if (!response.ok) {
                    throw new Error('Indholdet kunne ikke hentes');
                }
                return response.text();
            })
            .then(data => {
                container.innerHTML = data;
                this.onShown();
            })
            .catch(error => toastService.error(error.message));
    }

    this.onShown = function () {
        this.modalContainer = document.getElementById('copyModal');
        const registerSelect = this.getScopedElementById('copyRegisterSelect');
        if (registerSelect !== null) {
            this.registerChoicesSelect = initRegisterSelect(registerSelect);
        }
        const assetSelect = this.getScopedElementById('copyAssetSelect');
        if (assetSelect !== null) {
            this.assetChoicesSelect = initAssetSelectRisk(assetSelect);
        }
        const presentSelect = this.getScopedElementById('copyPresentAtMeetingSelect');
        if (presentSelect !== null) {
            this.presentSelect = choiceService.initUserSelect('copyPresentAtMeetingSelect', true, true);
        }

        this.userChoicesSelect = choiceService.initUserSelect("copyUserSelect");
        this.ouChoicesSelect = choiceService.initOUSelect("copyOuSelect");
        choiceService.bindOuToUser(this.userChoicesSelect, this.ouChoicesSelect);
        initFormValidationForForm("copyRiskModalForm",
            () => this.validate());

        this.copyAssessmentModal = new bootstrap.Modal(this.modalContainer);
        this.copyAssessmentModal.show();
    }

    this.validate = function () {
        let result = validateChoices(this.userChoicesSelect, this.ouChoicesSelect);
        if (this.assetChoicesSelect != null) {
            result &= checkInputField(this.assetChoicesSelect, true);
        } else if (this.registerChoicesSelect != null) {
            result &= validateChoices(this.registerChoicesSelect);
        }
        return result;
    }
}
