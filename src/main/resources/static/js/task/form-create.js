let token = document.getElementsByName("_csrf")[0].getAttribute("content");

document.addEventListener('click', async function(e) {
    if (e.target && e.target.id === 'saveAndContinueBtn') {
        e.preventDefault();
        e.stopPropagation();

        // Find the form within the modal
        let form = e.target.closest('.modal-content').querySelector('form');

        if (!form) {
            console.error("form not found");
            return;
        }

        const fd = new FormData(form);

        const formId = form.getAttribute('id');
        validateDeadlineNotBeforeStartDate(
            form.querySelector(`#${formId}TaskStartDate`),
            form.querySelector(`#${formId}TaskDeadline`)
        );

        // Validate form first
        if (!form.checkValidity()) {
            form.classList.add('was-validated');
            toastService.info("info", "Udfyld venligst alle påkrævede felter")
            return;
        }

        // Create data and send to backend
        await handleSubmit(fd, form);
    }
});

async function handleSubmit(fd, form) {
    try {
        // Create the task object with the form data
        const task = extractTaskFromFormData(fd, form);
        task.links = extractLinksFromForm(form);
        task.subTasks = extractSubTasksFromForm(form);

        const relations = (fd.getAll('relations') || []).map(v => parseInt(v));
        const riskData = extractRiskDataFromForm(fd, form);

        // Build request
        const data = {
            task: task,
            relations: relations,
            ...riskData
        };

        const response = await fetch('/rest/tasks/create', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Accept': 'application/json',
                'X-CSRF-TOKEN': token
            },
            body: JSON.stringify(data)
        });

        if (!response.ok) {
            const errorText = await response.text();
            console.error('Server error:', errorText);
            toastService.error('Kunne ikke oprette opgaven');
            return;
        }

        // Close the modal
        form.classList.remove('was-validated');

        let modal = form.closest('.modal');
        let bsModal = bootstrap.Modal.getInstance(modal) || new bootstrap.Modal(modal);
        bsModal.hide();

        // If we are on the tasks/index page we need to refresh the grid to show the new task
        await refreshTaskGridIfExists();

        // If we are on a threat assessment and add a task for a custom threat we need to refresh the page to show the new task
        if (riskData.taskRiskId) {
            if (window.location.pathname.includes('/risks/')) {
                window.location.reload();
            }
        }

        toastService.info("info", "Opgaven blev gemt");
    } catch (error) {
        toastService.error('Fejl under oprettelse af opgave');
    }
}

function extractTaskFromFormData(fd, form) {
    return {
        id: fd.get('id') || null,
        name: fd.get('name') || '',
        taskType: fd.get('taskType') || null,
        startDate: fd.get(form.id + 'TaskStartDate') || fd.get('startDate') || '',
        nextDeadline: fd.get(form.id + 'TaskDeadline') || fd.get('nextDeadline') || '',
        responsibleUserUuids: fd.getAll('responsibleUsers') || [],
        responsibleOuUuid: fd.get('responsibleOu') || null,
        departmentUuid: fd.get('department') || null,
        repetition: fd.get('repetition') || null,
        description: fd.get('description') || '',
        notifyResponsible: fd.get('notifyResponsible') === 'on' || fd.get('notifyResponsible') === 'true',
        includeInReport: fd.get('includeInReport') === 'on' || fd.get('includeInReport') === 'true',
        tagIds: (fd.getAll('tags') || []).map(v => parseInt(v)),
        notificationReminders: fd.getAll('notificationReminders') || [],
        taskDescriptionTemplateId: fd.get('taskDescriptionTemplate') ? parseInt(fd.get('taskDescriptionTemplate')) : null,
        links: [],
        subTasks: []
    };
}

function extractLinksFromForm(form) {
    const links = [];
    const rows = form.querySelectorAll('#linksEditContainer > div');

    rows.forEach(row => {
        const url = row.querySelector('input[name$=".url"]');
        const name = row.querySelector('input[name$=".name"]');
        if (url && url.value.trim()) {
            links.push({ name: name ? name.value.trim() : '', url: url.value.trim() });
        }
    });

    return links;
}

function extractSubTasksFromForm(form) {
    const subTasks = [];
    const subTaskInputs = form.querySelectorAll('#subTasksContainer input[type="text"]');

    subTaskInputs.forEach(input => {
        if (input.value.trim()) {
            subTasks.push({
                name: input.value.trim(),
                completed: false
            });
        }
    });

    return subTasks;
}

function extractRiskDataFromForm(fd, form) {
    return {
        taskRiskId: fd.get('taskRiskId') ? parseInt(fd.get('taskRiskId')) : null,
        riskCustomId: fd.get('riskCustomId') ? parseInt(fd.get('riskCustomId')) : null,
        riskCatalogIdentifier: fd.get('riskCatalogIdentifier') || null
    };
}

async function refreshTaskGridIfExists() {
    const hasTasksTable = document.getElementById('tasksDatatable') !== null;

    if (hasTasksTable) {
        // Only import if we need to refresh, i.e. we have the table that needs to be refreshed (and not on DOM load)
        try {
            const module = await import('./task-center.js');
            if (module.refreshTaskGrid) {
                module.refreshTaskGrid();
            }
        } catch (error) {
            console.debug('Could not load or execute task-center.js:', error);
        }
    }
}
