const MAX_FILE_SIZE = 1024 * 1024;
const SUPPORTED_FILE_NAME = /\.(xlsx|csv)$/i;

function pluralize(count, singular, plural) {
    return `${count} ${count === 1 ? singular : plural}`;
}

function fillRows(tbodyId, templateId, items, fill) {
    const template = document.getElementById(templateId);
    const rows = items.map(item => {
        const row = template.content.firstElementChild.cloneNode(true);
        fill(row, item);
        return row;
    });
    document.getElementById(tbodyId).replaceChildren(...rows);
}

function initCatalogImport() {
    const modalElement = document.getElementById('catalogImportModal');
    if (modalElement === null) {
        return;
    }

    const { previewUrl, importUrl, viewUrl } = modalElement.dataset;
    const catalogIdentifier = modalElement.dataset.catalogIdentifier || null;
    const isExistingCatalog = catalogIdentifier !== null;
    const csrfToken = document.getElementsByName('_csrf')[0].getAttribute('content');

    const form = document.getElementById('catalogImportForm');
    const title = document.getElementById('catalogImportTitle');
    const nameRow = document.getElementById('catalogImportNameRow');
    const nameInput = document.getElementById('catalogImportName');
    const hiddenRow = document.getElementById('catalogImportHiddenRow');
    const hiddenInput = document.getElementById('catalogImportHidden');
    const fileInput = document.getElementById('catalogImportFile');
    const receipt = document.getElementById('catalogImportReceipt');
    const errorAlert = document.getElementById('catalogImportError');
    const previewButton = document.getElementById('catalogImportPreviewButton');
    const backButton = document.getElementById('catalogImportBackButton');
    const confirmButton = document.getElementById('catalogImportConfirmButton');

    function clearError() {
        errorAlert.textContent = '';
        errorAlert.classList.add('d-none');
    }

    function showError(message) {
        errorAlert.textContent = message;
        errorAlert.classList.remove('d-none');
    }

    function showStep(step) {
        const isReceipt = step === 'receipt';
        form.classList.toggle('d-none', isReceipt);
        receipt.classList.toggle('d-none', !isReceipt);
        previewButton.classList.toggle('d-none', isReceipt);
        backButton.classList.toggle('d-none', !isReceipt);
        confirmButton.classList.toggle('d-none', !isReceipt);
    }

    function reset() {
        form.reset();
        title.textContent = isExistingCatalog ? 'Importér trusler' : 'Importér katalog';
        nameRow.classList.toggle('d-none', isExistingCatalog);
        hiddenRow.classList.toggle('d-none', isExistingCatalog);
        previewButton.disabled = false;
        confirmButton.disabled = false;
        clearError();
        showStep('form');
    }

    function validateForm() {
        if (!isExistingCatalog && nameInput.value.trim() === '') {
            return 'Angiv et navn til kataloget';
        }
        const file = fileInput.files[0];
        if (!file) {
            return 'Vælg en fil';
        }
        if (!SUPPORTED_FILE_NAME.test(file.name)) {
            return 'Filtypen understøttes ikke. Vælg en .xlsx- eller .csv-fil';
        }
        if (file.size > MAX_FILE_SIZE) {
            return 'Filen er for stor (maks. 1 MB)';
        }
        return null;
    }

    function createFormData(includeCatalogFields) {
        const formData = new FormData();
        formData.append('file', fileInput.files[0]);
        if (includeCatalogFields) {
            formData.append('name', nameInput.value.trim());
            formData.append('hidden', hiddenInput.checked);
        }
        return formData;
    }

    async function post(url, formData) {
        const response = await fetch(url, {
            method: 'POST',
            headers: { 'X-CSRF-TOKEN': csrfToken },
            body: formData
        });
        const body = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new Error(body.message || 'Importen mislykkedes. Prøv igen.');
        }
        return body;
    }

    function renderReceipt(preview) {
        document.getElementById('catalogImportSummary').textContent = preview.threatCount === 0
            ? 'Der blev ikke fundet nogen gyldige trusler'
            : `${pluralize(preview.threatCount, 'trussel', 'trusler')} fundet fordelt på ${pluralize(preview.types.length, 'type', 'typer')}`;

        fillRows('catalogImportTypes', 'catalogImportTypeRowTemplate', preview.types, (row, type) => {
            row.querySelector('[data-field="type"]').textContent = type.threatType;
            row.querySelector('[data-field="count"]').textContent = type.count;
        });

        const hasErrors = preview.errorCount > 0;
        document.getElementById('catalogImportErrors').classList.toggle('d-none', !hasErrors);
        document.getElementById('catalogImportErrorSummary').textContent =
            `${pluralize(preview.errorCount, 'række', 'rækker')} kunne ikke læses og springes over`;
        fillRows('catalogImportErrorRows', 'catalogImportErrorRowTemplate', preview.errors, (row, error) => {
            row.querySelector('[data-field="row"]').textContent = error.rowNumber;
            row.querySelector('[data-field="message"]').textContent = error.message;
        });

        const hiddenErrorCount = preview.errorCount - preview.errors.length;
        const moreErrors = document.getElementById('catalogImportMoreErrors');
        moreErrors.classList.toggle('d-none', hiddenErrorCount <= 0);
        moreErrors.textContent = `… og ${hiddenErrorCount} flere`;

        confirmButton.disabled = preview.threatCount === 0;
    }

    async function handlePreview() {
        clearError();
        const validationError = validateForm();
        if (validationError !== null) {
            showError(validationError);
            return;
        }

        previewButton.disabled = true;
        try {
            renderReceipt(await post(previewUrl, createFormData(false)));
            showStep('receipt');
        } catch (error) {
            showError(error.message);
        } finally {
            previewButton.disabled = false;
        }
    }

    async function handleConfirm() {
        clearError();
        confirmButton.disabled = true;
        try {
            if (isExistingCatalog) {
                await post(`${importUrl}/${catalogIdentifier}`, createFormData(false));
                window.location.reload();
            } else {
                const result = await post(importUrl, createFormData(true));
                window.location.href = `${viewUrl}${result.catalogIdentifier}`;
            }
        } catch (error) {
            showError(error.message);
            confirmButton.disabled = false;
        }
    }

    modalElement.addEventListener('show.bs.modal', reset);
    previewButton.addEventListener('click', handlePreview);
    confirmButton.addEventListener('click', handleConfirm);
    backButton.addEventListener('click', () => {
        clearError();
        showStep('form');
    });
    form.addEventListener('submit', event => {
        event.preventDefault();
        handlePreview();
    });
}

document.addEventListener('DOMContentLoaded', initCatalogImport);