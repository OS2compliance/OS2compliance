import { showConfirm } from "../dialog-service.js";

// Larger files are refused before the controller can explain why
const MAX_ICON_BYTES = 256 * 1024;
const EDIT_MODAL_ID = 'editApiKeyModal';
const EDIT_ICON_ID = 'editIcon';

document.addEventListener('DOMContentLoaded', () => {
    initCopyButton();
    initIconSizeCheck();
    initEditButtons();
    confirmBeforeSubmit('.renewApiKeyForm', (name) => ({
        title: `Forny API-nøglen til ${name}?`,
        text: 'Den nuværende nøgle holder op med at virke med det samme. Felterne, systemet vedligeholder, forbliver låst.',
    }));
    confirmBeforeSubmit('.deleteApiKeyForm', (name) => ({
        title: `Slet API-nøglen ${name}?`,
        text: 'Integrationer der bruger nøglen, mister adgangen med det samme, og felterne, systemet vedligeholder, låses op. Spær nøglen for at beholde låsene.',
    }));
});

function initCopyButton() {
    const copyButton = document.getElementById('copyApiKeyButton');
    copyButton?.addEventListener('click', async () => {
        const input = document.getElementById('newApiKey');
        try {
            await navigator.clipboard.writeText(input.value);
            copyButton.textContent = 'Kopieret';
        } catch {
            // Clipboard access can be refused; a selected key can still be copied by hand.
            input.select();
        }
    });
}

function initIconSizeCheck() {
    document.querySelectorAll('input[name="icon"]').forEach(input => {
        input.addEventListener('change', () => {
            input.setCustomValidity(input.files[0]?.size > MAX_ICON_BYTES ? 'Ikonet må højst fylde 256 KB.' : '');
            input.reportValidity();
        });
    });
}

function initEditButtons() {
    const editModal = document.getElementById(EDIT_MODAL_ID);
    const iconInput = document.getElementById(EDIT_ICON_ID);
    document.querySelectorAll('.editApiKeyButton').forEach(button => {
        button.addEventListener('click', () => {
            editModal.querySelector('form').action = button.dataset.action;
            document.getElementById('editName').value = button.dataset.name;
            document.getElementById('editReadOnly').checked = button.dataset.readOnly === 'true';
            document.getElementById('editBlocked').checked = button.dataset.blocked === 'true';
            iconInput.value = '';
            iconInput.setCustomValidity('');
            bootstrap.Modal.getOrCreateInstance(editModal).show();
        });
    });
}

function confirmBeforeSubmit(formSelector, dialogFor) {
    document.querySelectorAll(formSelector).forEach(form => {
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (await showConfirm(dialogFor(form.dataset.name))) {
                form.submit();
            }
        });
    });
}
