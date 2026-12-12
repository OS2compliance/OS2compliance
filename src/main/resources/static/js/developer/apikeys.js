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

const editModal = document.getElementById('editApiKeyModal');
document.querySelectorAll('.editApiKeyButton').forEach(button => {
    button.addEventListener('click', () => {
        editModal.querySelector('form').action = button.dataset.action;
        document.getElementById('editName').value = button.dataset.name;
        document.getElementById('editReadOnly').checked = button.dataset.readOnly === 'true';
        document.getElementById('editOnBehalfOf').checked = button.dataset.onBehalfOf === 'true';
        bootstrap.Modal.getOrCreateInstance(editModal).show();
    });
});

document.querySelectorAll('.deleteApiKeyForm').forEach(form => {
    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const confirmed = await showConfirm({
            title: `Slet API-nøglen ${form.dataset.name}?`,
            text: 'Integrationer der bruger nøglen, mister adgangen med det samme.',
        });
        if (confirmed) {
            form.submit();
        }
    });
});
