import { showConfirm } from "../dialog-service.js";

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

// Larger files are refused before the controller can explain why
const MAX_ICON_BYTES = 256 * 1024;
document.querySelectorAll('input[name="icon"]').forEach(input => {
    input.addEventListener('change', () => {
        input.setCustomValidity(input.files[0]?.size > MAX_ICON_BYTES ? 'Ikonet må højst fylde 256 KB.' : '');
        input.reportValidity();
    });
});

const editModal = document.getElementById('editApiKeyModal');
document.querySelectorAll('.editApiKeyButton').forEach(button => {
    button.addEventListener('click', () => {
        editModal.querySelector('form').action = button.dataset.action;
        document.getElementById('editName').value = button.dataset.name;
        document.getElementById('editReadOnly').checked = button.dataset.readOnly === 'true';
        document.getElementById('editBlocked').checked = button.dataset.blocked === 'true';
        document.getElementById('editIcon').value = '';
        document.getElementById('editIcon').setCustomValidity('');
        bootstrap.Modal.getOrCreateInstance(editModal).show();
    });
});

document.querySelectorAll('.renewApiKeyForm').forEach(form => {
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const confirmed = await showConfirm({
            title: `Forny API-nøglen til ${form.dataset.name}?`,
            text: 'Den nuværende nøgle holder op med at virke med det samme. Felterne, systemet vedligeholder, forbliver låst.',
        });
        if (confirmed) {
            form.submit();
        }
    });
});

document.querySelectorAll('.deleteApiKeyForm').forEach(form => {
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const confirmed = await showConfirm({
            title: `Slet API-nøglen ${form.dataset.name}?`,
            text: 'Integrationer der bruger nøglen, mister adgangen med det samme, og felterne, systemet vedligeholder, låses op. Spær nøglen for at beholde låsene.',
        });
        if (confirmed) {
            form.submit();
        }
    });
});
