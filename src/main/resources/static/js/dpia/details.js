import initRelatedTagList from "../tags/related-tag-list.js";

document.addEventListener("DOMContentLoaded", function (event) {
    assetDpiaService = new AssetDpiaService()
    assetDpiaService.init()
    assetDpiaService.initDpia()
    initRelatedTagList();
})


function AssetDpiaService() {
    this.screeningBadgeElem = null;
    this.recommendationElem = null;
    this.recommendationCardElem = null;

    this.screeningStats = {};
    this.screeningCategoryStats = {};
    this.screeeningAnsweredCount = 0;
    this.screeningCategoriesFlagged = 0;
    this.screeningRed = false;
    this.screeningYellow = false;

    this.init = function () {

        this.screeningBadgeElem = document.getElementById("dpiaBadge2");
        this.recommendationElem = document.getElementById("recommendation");
        this.recommendationCardElem = document.getElementById("recommendationCard");
        this.handleAnswerChange();
        this.initQualityAssuranceCheckboxes()
        this.initCommentField()
        this.initSetRevisionInterval()
    }

    this.initSetRevisionInterval = () => {
        const button = document.getElementById("setRevisionIntervalButton");
        if (button) {
            button.addEventListener("click", () => {
                const dpiaId = button.dataset.dpiaId
                this.setRevisionInterval(dpiaId)
            })
        }
    }

    this.initCommentField = () => {
        const commentFieldElement = document.getElementById('dpiaCommentArea')
        commentFieldElement.addEventListener('change', async (event) => {
            if (commentFieldElement !== null) {
                this.onCommentEdit(commentFieldElement.value)
            }
        })
    }

    this.onCommentEdit = async (commentValue) => {

        const data = {
            dpiaId: dpiaId,
            comment: commentValue
        }
        const url = `${restUrl}/comment/update`
        const response = await fetch(url, {
            method: "POST",
            headers: {
                'X-CSRF-TOKEN': token,
                "Content-Type": "application/json"
            },
            body: JSON.stringify(data)
        })

        if (!response.ok) {
            toastService.error(response.statusText)
        }

        toastService.info("Valg gemt")
    }


    this.updateStatistics = function () {
        this.screeningStats = Array.from(document.querySelectorAll("select[id^='dpia-']"))
            .map(e => {
                return {
                    id: e.id,
                    value: this.getElementValue(e),
                    answered: e.value !== '',
                    category: e.dataset.category
                }
            });
        this.screeeningAnsweredCount = this.screeningStats.reduce((acc, e) => e.answered ? acc + 1 : acc, 0);
        this.screeningCategoryStats = this.screeningStats.reduce((acc, e) => {
            acc[e.category] = !!acc[e.category] || e.value;
            return acc;
        }, {});
        this.screeningCategoriesFlagged = Object.entries(this.screeningCategoryStats).reduce((acc, e) => {
            return acc + (e[1] ? 1 : 0);
        }, 0);
        let alwaysRedAnswer = this.screeningStats.filter(e => e.id === 'dpia-7' && e.value).length > 0;
        this.screeningRed = this.screeningCategoriesFlagged >= 2 || alwaysRedAnswer;
        this.screeningYellow = !this.screeningRed && this.screeningCategoriesFlagged > 0;
    }

    this.updateDpiaBadges = function () {
        if (this.tabBadgeElem) {
            this.tabBadgeElem.classList.value = 'badge';
        }
        this.screeningBadgeElem.classList.value = 'badge';
        if (this.screeningRed) {
            if (this.tabBadgeElem) {
                this.tabBadgeElem.classList.add("bg-red");
            }
            this.screeningBadgeElem.classList.add("bg-red");
        } else if (this.screeningYellow) {
            if (this.tabBadgeElem) {
                this.tabBadgeElem.classList.add("bg-yellow");
            }
            this.screeningBadgeElem.classList.add("bg-yellow");
        } else if (this.screeeningAnsweredCount > 0) {
            if (this.tabBadgeElem) {
                this.tabBadgeElem.classList.add("bg-green");
            }
            this.screeningBadgeElem.classList.add("bg-green");
        } else {
            if (this.tabBadgeElem) {
                this.tabBadgeElem.classList.add("bg-gray-800");
            }
            this.screeningBadgeElem.classList.add("bg-gray-800");
        }
    };

    this.setFieldScreening = function (fieldName, value) {
        putData(`/rest/assets/${dpiaId}/dpiascreening/setfield?name=${fieldName}&value=${value}`)
            .then(defaultResponseHandler)
            .catch(defaultErrorHandler)
    }

    this.handleAnswerChange = function (event) {
        this.saveScreeningChanges(event)
        this.updateStatistics();
        let maxForYellowExceeded = this.screeningCategoriesFlagged >= 2;
        this.screeningStats.forEach(status => {
            this.setBadge(status, maxForYellowExceeded);
        });
        this.updateRecommendation();
        this.updateDpiaBadges();

    }

    this.updateRecommendation = function () {
        this.recommendationCardElem.classList.remove("border-danger", "border-warning", "border-light");
        if (this.screeningRed) {
            this.recommendationElem.textContent = "Du skal udføre konsekvensanalyse da behandlingen sandsynligvis indebærer en høj risiko for de registrerede (se røde bekymringer)";
            this.recommendationCardElem.classList.add("border-danger");
        } else if (this.screeningYellow) {
            this.recommendationElem.textContent = "Du skal ikke udføre konsekvensanalyse da behandlingen sandsynligvis indebærer risiko for de registrerede, men ikke en høj risiko (se gule bekymringer)";
            this.recommendationCardElem.classList.add("border-warning");
        } else {
            this.recommendationElem.textContent = "Du skal ikke udføre konsekvensanalyse da behandlingen sandsynligvis ikke indebærer risiko for de registrerede";
            this.recommendationCardElem.classList.add("border-light");
        }
    }

    this.getElementValue = function (element) {
        if (element.value) {
            return element.value === 'dpia-yes' || element.value === 'dpia-partially' || element.value === 'dpia-dont-know';
        } else {
            return false;
        }
    }

    this.setBadge = function (screeningStatus, maxForYellowExceeded) {
        let element = document.getElementById(screeningStatus.id);
        if (screeningStatus.value === false) {
            element.parentElement.nextElementSibling.innerHTML = '<div class="d-block mx-auto badge bg-gray-800">Blank</div>';
        } else {
            if (maxForYellowExceeded || screeningStatus.id === "dpia-7") {
                element.parentElement.nextElementSibling.innerHTML = '<div class="d-block mx-auto badge bg-danger">Rød</div>';
            } else {
                element.parentElement.nextElementSibling.innerHTML = '<div class="d-block mx-auto badge bg-warning">Gul</div>';
            }
        }
    }

    this.saveScreeningChanges = async (event) => {
        if (!event) {
            return;
        }
        const target = event.target
        const choiceIdentifier = target.id
        const selectedOption = target.selectedOptions[0]
        const data = {
            "dpiaId": dpiaId,
            "answer": selectedOption.value,
            "choiceIdentifier": choiceIdentifier
        }

        const url = `${restUrl}/screening/update`
        const response = await fetch(url, {
            method: "POST",
            headers: {
                'X-CSRF-TOKEN': token,
                "Content-Type": "application/json"
            },
            body: JSON.stringify(data)
        })

        if (!response.ok) {
            toastService.error(response.statusText)
        }

        toastService.info("Valg gemt")
    }


    this.initDpia = () => {
        const readOnly = document.getElementById('changeableInput');
        let editors = document.querySelectorAll('.responses');
        for (let i = 0; i < editors.length; ++i) {
            const textarea = editors[i];
            window.CreateImageCkEditor(`/rest/file/img/upload`, editors[i], editor => {
                if (readOnly && readOnly.value === 'true') {
                    editor.enableReadOnlyMode('no-permissions')
                }
                editor.editing.view.document.on('blur', () => {
                    setFieldDpiaResponse(textarea.dataset.questionid, "response", editor.getData());
                });
            });
        }

        let conclusionEditor = document.getElementById('conclusion');
        window.CreateCkEditor(conclusionEditor, editor => {
            editor.editing.view.document.on('blur', () => {
                setFieldDpia("conclusion", editor.getData());
            });
        });

        // Bind foldable section events after content is loaded
        const sectionRows = document.querySelectorAll('.dpiaSchemaSectionTr');
        for (let i = 0; i < sectionRows.length; i++) {
            var row = sectionRows[i];
            var sectionId = row.dataset.sectionid;
            handleSectionRow(sectionId);
            row.addEventListener('click', sectionRowClicked, false);
        }

        const openedSection = sessionStorage.getItem(`openedDPIASectionId${dpiaId}`);
        if (openedSection !== null && openedSection !== undefined) {
            handleSectionRow(openedSection);
        }

        // Bind change event for checkboxes
        const checkboxes = document.querySelectorAll('input[type="checkbox"][id^="sectionCheckbox"]');
        for (let i = 0; i < checkboxes.length; i++) {
            checkboxes[i].addEventListener('click', (event) => event.stopPropagation()); // do not fold out/in section
            checkboxes[i].addEventListener('change', checkboxChanged);
        }

        const selectThreatAssessmentCheckboxes = document.querySelectorAll('.selectThreatAssessment');
        for (let i = 0; i < selectThreatAssessmentCheckboxes.length; i++) {
            selectThreatAssessmentCheckboxes[i].addEventListener('change', handleSelectThreatAssessmentCheckboxes);
        }

        // init send to select
        let responsibleSelect = document.getElementById('sendReportTo');
        if (responsibleSelect !== null) {
            choiceService.initUserSelect('sendReportTo', true, true);
        }
    }

    this.initQualityAssuranceCheckboxes = () => {
        const container = document.getElementById('qualityCheckboxesContainer')
        container.addEventListener('change', async (event) => {
            const target = event.target
            if (target.type === "checkbox" && target.classList.contains('qualityCheck')) {
                const checkedBoxValues = [...container.querySelectorAll('.qualityCheck')]
                    .filter((checkboxInput) => checkboxInput.checked)
                    .map((checkboxInput) => checkboxInput.value)
                const data = {
                    "dpiaId": dpiaId,
                    "dpiaQualityCheckValues": checkedBoxValues
                }

                const url = `${restUrl}/qualityassurance/update`
                const response = await fetch(url, {
                    method: "POST",
                    headers: {
                        'X-CSRF-TOKEN': token,
                        "Content-Type": "application/json"
                    },
                    body: JSON.stringify(data)
                })

                if (!response.ok) {
                    toastService.error(response.statusText)
                }

                toastService.info("Valg gemt")
            }
        })
    }

    this.setRevisionInterval = async function (dpiaId) {
        try {
            const response = await fetch(`/dpia/${dpiaId}/revision`)

            if (!response.ok) {
                console.error(response.statusText)
                return;
            }

            const data = await response.text()

            let dialog = document.getElementById('revisionIntervalDialog');
            if (!dialog || !data) {
                console.error("Missing dialog element or missing data")
                return;
            }
            dialog.innerHTML = data;
            const revisionContainer = document.getElementById('revisionIntervalDialog')
            if (!revisionContainer) {
                console.error("missing container")
                return;
            }
            let revisionDialog = new bootstrap.Modal(revisionContainer);
            revisionDialog.show();
            initDatepicker("#nextRevisionBtn", "#nextRevision");
        } catch (error) {
            toastService.error("Kan ikke finde dialog")
            console.error(error);
        }
    }
}

function handleSectionRow(sectionId) {
    var show = false;
    var icon = document.getElementById("sectionIcon" + sectionId);
    const belongingRows = document.querySelectorAll('.sectionRow' + sectionId);

    for (var i = 0; i < belongingRows.length; i++) {
        var elem = belongingRows[i];
        if (elem.hidden) {
            if (i == 0) {
                show = true;
            }
            elem.hidden = false;
        } else {
            elem.hidden = true;
        }
    }

    if (show) {
        icon.classList.add("pli-arrow-up");
        icon.classList.remove("pli-arrow-down");
    } else {
        icon.classList.remove("pli-arrow-up");
        icon.classList.add("pli-arrow-down");
    }
}

function sectionRowClicked() {
    var sectionId = this.dataset.sectionid;
    sessionStorage.setItem(`openedDPIASectionId${dpiaId}`, sectionId);
    handleSectionRow(sectionId);
}

function checkboxChanged(event) {
    const sectionId = event.target.dataset.sectionid;
    const checked = event.target.checked;
    setFieldDpiaResponse(sectionId, "selected", !checked);
}

function handleSelectThreatAssessmentCheckboxes(event) {
    let selected = '';
    const selectThreatAssessmentCheckboxes = document.querySelectorAll('.selectThreatAssessment');
    for (let i = 0; i < selectThreatAssessmentCheckboxes.length; i++) {
        let checkbox = selectThreatAssessmentCheckboxes[i];
        const threatId = checkbox.dataset.threatid;
        const checked = checkbox.checked;
        if (checked) {
            selected = selected + threatId + ",";
        }
    }
    setFieldDpia("checkedThreatAssessmentIds", selected.slice(0, -1));
}

function setFieldDpiaResponse(id, fieldName, value) {
    var data = {
        "id": id,
        "fieldName": fieldName,
        "value": value
    };
    putData(`/rest/dpia/${dpiaId}/response/setfield`, data)
        .then(defaultResponseHandler)
        .catch(defaultErrorHandler);
}

function setFieldDpia(fieldName, value) {
    var data = {
        "fieldName": fieldName,
        "value": value
    };
    putData(`/rest/dpia/${dpiaId}/setfield`, data)
        .then(defaultResponseHandler)
        .catch(defaultErrorHandler);
}

function mailReport() {
    var sendReportTo = document.getElementById('sendReportTo').value;
    var reportMessage = document.getElementById('reportMessage').value;
    var signReport = document.getElementById('signReport').checked;
    let alsoSendTo = document.getElementById('alsoSendTo');
    let selectedValues = [...alsoSendTo.selectedOptions].map(option => option.value);

    var data = {
        "sendTo": sendReportTo,
        "message": reportMessage,
        "sign": signReport,
        "alsoSendTo": selectedValues
    };

    postData(`/rest/dpia/${dpiaId}/mailReport`, data).then((response) => {
        if (!response.ok) {
            throw new Error(`${response.status} ${response.statusText}`);
        }
        toastService.info("Sendt");
        document.querySelector('#sendReportModal .btn-close').click();
    }).catch(error => {
        toastService.error(error)
    });
}

// modul-scope: inline onclick i sendReportModal kan ikke se den ellers
window.mailReport = mailReport;
