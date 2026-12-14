let createRegisterService = new CreateRegisterService();
let editRegisterService = new EditRegisterService();
let copyRegisterService = new CopyRegisterService();
document.addEventListener("DOMContentLoaded", function() {
    createRegisterService.init();
    editRegisterService.init();
    copyRegisterService.init();
});

function CreateRegisterService() {
    this.init = function() {}

    this.show = function() {
        fetch(formUrl)
            .then(response => response.text()
                .then(data => {
                    let dialog = document.getElementById('createRegisterDialog');
                    dialog.innerHTML = data;
                    this.onLoaded();
                    const editRegisterModal = new bootstrap.Modal(dialog);
                    editRegisterModal.show();
                    initFormValidationForForm('createForm');
                }))
            .catch(error => {toastService.error(error); console.error(error)});
    }

    this.onLoaded = function() {
        choiceService.initUserSelect('createFormUserSelect', false);
        choiceService.initOUSelect('createFormOuSelect', false);
    }

}

function EditRegisterService() {
    this.init = function() {}

    this.show = function(registerId) {
        fetch(`${formUrl}?id=${registerId}`)
            .then(response => response.text()
                .then(data => {
                    let dialog = document.getElementById('editRegisterDialog');
                    dialog.innerHTML = data;
                    this.onLoaded();
                    const createRegisterModal = new bootstrap.Modal(dialog);
                    createRegisterModal.show();
                    initFormValidationForForm('editForm');
                }))
            .catch(error => {toastService.error(error); console.error(error);});
    }

    this.onLoaded = function() {
        choiceService.initUserSelect('editFormUserSelect', false);
        choiceService.initOUSelect('editFormOuSelect', false);
    }
}

function CopyRegisterService() {
    this.init = function() {}

    this.show = function(registerId) {
        fetch(`${copyUrl}${registerId}/copy`)
            .then(response => {
                if (!response.ok) {
                    throw new Error(`Kunne ikke åbne dialogen (${response.status})`);
                }
                return response.text();
            })
            .then(data => {
                const dialog = document.getElementById('copyRegisterDialog');
                dialog.innerHTML = data;
                initFormValidationForForm('copyRegisterForm');
                dialog.addEventListener('shown.bs.modal', () => document.getElementById('copyRegisterName').focus(), {once: true});
                const copyRegisterModal = new bootstrap.Modal(dialog);
                copyRegisterModal.show();
            })
            .catch(error => {toastService.error(error); console.error(error);});
    }
}
