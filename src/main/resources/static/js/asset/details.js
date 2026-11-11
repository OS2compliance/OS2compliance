
let assetDetailsService = new AssetDetailsService();
let assetDpiaService = new AssetDpiaService();
let assetRiskKitosService = new AssetRiskKitosService();
let assetDpiaKitosService = new AssetDpiaKitosService();
document.addEventListener("DOMContentLoaded", function (event) {
    assetDetailsService.init();
    assetDpiaService.init();
    assetRiskKitosService.init();
});

function AssetDpiaKitosService() {
    this.confirmSync = function () {
        Swal.fire({
                    text: `Er du sikker på du vil synkronisere DPIA til OS2kitos?`,
                    icon: 'warning',
                    showCancelButton: true,
                    confirmButtonColor: '#03a9f4',
                    cancelButtonColor: '#df5645',
                    confirmButtonText: 'Ja',
                    cancelButtonText: 'Nej'
                }).then((result) => {
                    if (result.isConfirmed) {
                        fetch(`/rest/assets/${assetId}/dpia/kitos`,
                            {method: "POST", headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': token}})
                            .then(response => {
                                if (response.status == 200) {
                                    toastService.info("Opdatering af OS2kitos DPIA er sat i kø, og kan forventes at være opdateret inden for ganske kort tid.", "", "5000")
                                } else {
                                    toastService.error("Der opstod en fejl")
                                }
                            })
                            .catch(error => toastService.error(error));
                    }
                });
    }
}

function AssetRiskKitosService() {

    this.init = function () {
        const datePicker = initDatepicker("#riskAssessmentConductedDateBtn", "#riskAssessmentConductedDate");

        const form = document.getElementById("riskAssessmentKitosSyncForm");
        form.addEventListener("submit", (event) => this.validateFormBeforeSubmit(event, form));
    }

    this.resetForm = function () {
        const form = document.getElementById("riskAssessmentKitosSyncForm");
        form.querySelector("#autoFill").checked = true;
        form.querySelector("#riskAssessmentConducted").checked = false;
        form.querySelector("#riskAssessmentConductedDate").value = "";
        form.querySelector("#result").value = "";
        this.toggleReadonlyFields(true);
    }

    this.openModal = function () {
        const modalElement = document.getElementById("riskAssessmentKitosModal");
        const modal = new bootstrap.Modal(modalElement);
        modal.show();

        this.handleAutoFill();
    }

    this.handleAutoFill = function () {
        const autoFillChecked = document.getElementById("autoFill").checked;
        this.toggleReadonlyFields(autoFillChecked);

        if (autoFillChecked) {
            document.getElementById("riskAssessmentConducted").checked = assessment != null;
            document.getElementById("riskAssessmentConductedDate").value = formatDateToDdMmYyyy(newestRiskAssessmentDate);
            document.getElementById("result").value = assessment;
        }
    }

    this.toggleReadonlyFields = function (lock) {
        document.getElementById("riskAssessmentConductedDate").disabled = lock;
        document.getElementById("result").disabled = lock;
        document.getElementById("riskAssessmentConductedDateBtn").disabled = lock;
    }

    this.validateFormBeforeSubmit = (event, form) => {
        let valid = true;
        let invalidFields = [];

        // validate date field
        const dateInput = form.querySelector('input[name="riskAssessmentConductedDate"]');
        if (dateInput) {
            const val = dateInput.value.trim();
            const feedback = dateInput.parentElement.querySelector('.invalid-feedback');
            const isValid = val === "" || isValidDateDMY(val);

            if (!isValid) {
                valid = false;
                invalidFields.push(dateInput);
            }
            assetRiskKitosService.setFieldValidity(dateInput, feedback, isValid);
        }

        if (!valid) {
            event.preventDefault();
            if (invalidFields.length > 0) {
                invalidFields[0].scrollIntoView({behavior: 'smooth', block: 'center'});
                invalidFields[0].focus();
            }
        } else {
            // enable fields if disabled, to make sure they are included in the form on submit
            document.getElementById("riskAssessmentConductedDate").disabled = false;
            document.getElementById("result").disabled = false;
        }
    };

    this.setFieldValidity = (field, feedback, isValid) => {
        if (isValid) {
            field.classList.remove("is-invalid");
            if (feedback) feedback.style.display = "none";
        } else {
            field.classList.add("is-invalid");
            if (feedback) feedback.style.display = "block";
        }
    };
}

function AssetDetailsService() {
    const AssessmentColorMap = {
        GRAY: 'bg-gray-800',
        RED: 'bg-red',
        YELLOW: 'bg-yellow',
        ORANGE: 'bg-orange',
        GREEN: 'bg-green',
        LIGHT_GREEN: 'bg-green-300'
    }

    // Might be extended later
    const AssessmentBadgeMap = {
        BADGE: 'badge'
    }

    // All classes the updateRiskAssessmentBadge and updateTiaBadge functions are responsible for — only these get removed/replaced
    const MANAGED_CLASSES = new Set([
        AssessmentBadgeMap.BADGE,
        ...Object.values(AssessmentColorMap)
    ]);

    this.init = function() {
        this.initProductLinks();
        this.updateRiskAssessmentBadge();
        this.updateTiaBadge();
        this.setTreatAssessmentVisibility(!asset.threatAssessmentOptOut);
        this.setTiaVisibility(!asset.tiaOptOut);
    }

    this.setField = function (fieldName, value) {
        putData(`/rest/assets/${assetId}/setfield?name=${fieldName}&value=${value}`)
            .then(defaultResponseHandler)
            .catch(defaultErrorHandler)
    }

    this.setTreatAssessmentVisibility = function(show) {
        const threatView = document.getElementById('threatAssessmentView');
        const threatOptOut = document.getElementById('threatAssessmentOptOutView');

        if (threatView) {
            threatView.style.display = show ? 'block' : 'none';
        }
        if (threatOptOut) {
            threatOptOut.style.display = show ? 'none' : 'block';
        }
    }

    this.updateThreatAssessmentOptOutReason = function(elem) {
        this.setField('threatAssessmentOptOutReason', elem.value);
    }

    this.updateRiskAssessmentBadge = function() {
        let badgeElem = document.getElementById('riskAssessmentBadge');
        if (!badgeElem) {
            return;
        }
        MANAGED_CLASSES.forEach(cls => badgeElem.classList.remove(cls));
        ensureElementHasClass(badgeElem, AssessmentBadgeMap.BADGE);
        if (asset.threatAssessmentOptOut === true) {
            ensureElementHasClass(badgeElem, AssessmentColorMap.GRAY);
        } else {
            const colorClass = AssessmentColorMap[assessment] || AssessmentColorMap.GRAY;
            ensureElementHasClass(badgeElem, colorClass);
        }
    }

    this.setRiskAssessmentOptOut = function(checkboxElem) {
        let optOut = checkboxElem.checked;
        asset.threatAssessmentOptOut = optOut;
        let optOutBoolean = optOut ? 'true' : 'false';
        this.setField('threatAssessmentOptOut', optOutBoolean);
        this.updateRiskAssessmentBadge();
        this.setTreatAssessmentVisibility(!optOut);
    }

    this.setTiaOptOut = function(checkboxElem) {
        let optOut = checkboxElem.checked;
        asset.tiaOptOut = optOut;
        // Convert to string for backend
        let optOutBooleanStr = optOut ? 'true' : 'false';
        this.setField('tiaOptOut', optOutBooleanStr);
        this.updateTiaBadge();
        this.setTiaVisibility(!optOut);
    }

    this.setTiaVisibility = function(show) {
        const tiaView = document.getElementById('tiaView');
        const tiaOptOut = document.getElementById('tiaOptOutView');

        if (tiaView) {
            tiaView.classList.toggle('d-none', !show);
        }
        if (tiaOptOut) {
            tiaOptOut.classList.toggle('d-none', show);
        }
    }

    this.updateTiaOptOutReason = function(elem) {
        this.setField('tiaOptOutReason', elem.value);
    }

    this.updateTiaBadge = function() {
        let badgeElem = document.getElementById('tiaBadge');
        if (!badgeElem) {
            return;
        }
        const tiaAssessment = badgeElem?.dataset.assessment;
        MANAGED_CLASSES.forEach(cls => badgeElem.classList.remove(cls));
        ensureElementHasClass(badgeElem, AssessmentBadgeMap.BADGE);
        if (asset.tiaOptOut === true) {
            ensureElementHasClass(badgeElem, AssessmentColorMap.GRAY);
        } else {
            const colorClass = AssessmentColorMap[tiaAssessment] || AssessmentColorMap.GRAY;
            ensureElementHasClass(badgeElem, colorClass);
        }
    }

    this.initProductLinks = function() {
        const container = document.getElementById("productLinksEditContainer");
        if (container) {
            container.addEventListener("click", (e) => {
                const btn = e.target.closest(".removeLinkBtn");
                if (btn) {
                    this.removeProductLink(btn);
                }
            });
        }
    }

    this.addProductLink = function() {
        const container = document.getElementById("productLinksEditContainer");
        fetch("/assets/link-row")
            .then(response => {
                if (!response.ok) {
                    throw new Error("Kunne ikke tilføje link");
                }
                return response.text();
            })
            .then(html => {
                container.insertAdjacentHTML("beforeend", html);
                assetDetailsService.reindexProductLinks();
            })
            .catch(error => { toastService.error(error); console.error(error); });
    }

    this.removeProductLink = function(btn) {
        const div = btn.closest("#productLinksEditContainer > div");
        div.remove();
        assetDetailsService.reindexProductLinks();
    }

    this.reindexProductLinks = function() {
        const container = document.getElementById("productLinksEditContainer");
        const children = container.children;

        for (let i = 0; i < children.length; i++) {
            const nameInput = children[i].querySelector('input[name$=".name"]');
            if (nameInput) {
                nameInput.name = `productLinks[${i}].name`;
            }
            const urlInput = children[i].querySelector('input[name$=".url"]');
            if (urlInput) {
                urlInput.name = `productLinks[${i}].url`;
            }
        }
    }

}

function AssetDpiaService() {
    this.dpiaViewElem = null;
    this.dpiaOptOutViewElem = null;

    this.init = function() {
        this.dpiaViewElem = document.getElementById('dpiaView');
        this.dpiaOptOutViewElem = document.getElementById('dpiaOptOutTextView');
        this.setDpiaVisibility(!asset.dpiaOptOut);
    }

    this.setDpiaVisibility = function (visible) {
        if (this.dpiaViewElem) {
            this.dpiaViewElem.style.display = visible ? 'block' : 'none';
        }
        if (this.dpiaOptOutViewElem) {
            this.dpiaOptOutViewElem.style.display = visible ? 'none' : 'block';
        }
    }

    this.setDpiOptOut = function (checkboxElem) {
        let optOut = checkboxElem.checked;
        asset.dpiaOptOut = optOut;
        let optOutBoolean = optOut ? 'true' : 'false';
        assetDetailsService.setField('dpiaOptOut', optOutBoolean);
        // this.updateDpiaBadges();
        this.setDpiaVisibility(!optOut);
    }

    this.updateDpiaOptOutReason = function(elem) {
        assetDetailsService.setField('dpiaOptOutReason', elem.value);
    }

    this.editConsequenceLink = function() {
        document.getElementById('consequenceLinkSaveBtn').style.display = 'block';
        document.getElementById('consequenceLinkInput').style.display = 'block';
        document.getElementById('consequenceLinkEditBtn').style.display = 'none';
        document.getElementById('consequenceLink').style.display = 'none';
    }

    this.saveConsequenceLink = function() {
        let linkInput = document.getElementById('consequenceLinkInput');
        let linkTag = document.getElementById('consequenceLink');

        linkTag.text = linkInput.value;

        document.getElementById('consequenceLinkSaveBtn').style.display = 'none';
        linkInput.style.display = 'none';
        document.getElementById('consequenceLinkEditBtn').style.display = 'inline-block';
        linkTag.style.display = 'inline-block';

        this.setFieldScreening("consequenceLink", linkInput.value)
    }

    this.setFieldScreening = function (fieldName, value) {
        putData(`/rest/assets/${assetId}/dpiascreening/setfield?name=${fieldName}&value=${value}`)
        .then(defaultResponseHandler)
        .catch(defaultErrorHandler)
    }

}

