import {EditRiskService, CopyRiskService, deleteRiskAssessment} from "./risk-assessment-actions.js";
import initRelatedTagList from "../tags/related-tag-list.js";

const editRiskService = new EditRiskService({returnToView: true});
const copyRiskService = new CopyRiskService();

document.addEventListener('DOMContentLoaded', () => {
    const container = document.getElementById('riskAssessmentTabs');
    if (!container) {
        return;
    }

    window.history.replaceState({threatAssessmentId: window.riskId}, '');
    window.addEventListener('popstate', (event) => {
        const threatAssessmentId = event.state?.threatAssessmentId;
        if (threatAssessmentId) {
            loadAssessment(threatAssessmentId)
                .catch(error => toastService.error(error.message));
        }
    });

    initRiskAssessmentTabs();
});

function initRiskAssessmentTabs() {
    const container = document.getElementById('riskAssessmentTabs');
    if (!container) {
        return;
    }

    initActionsDropdown(container);
    bindTabClicks(container);
}

function bindTabClicks(container) {
    container.querySelectorAll('.risk-assessment-nav-tabs .nav-link').forEach(tab => {
        tab.addEventListener('click', () => {
            if (tab.classList.contains('active')) {
                return;
            }
            switchToAssessment(tab.dataset.threatAssessmentId);
        });
    });
}

function switchToAssessment(threatAssessmentId) {
    const tabContentUrl = document.getElementById('riskAssessmentTabs').dataset.tabContentUrl;
    loadAssessment(threatAssessmentId)
        .then(() => window.history.pushState({threatAssessmentId}, '', `${tabContentUrl}${threatAssessmentId}`))
        .catch(error => toastService.error(error.message));
}

function loadAssessment(threatAssessmentId) {
    const tabContentUrl = document.getElementById('riskAssessmentTabs').dataset.tabContentUrl;

    return fetch(`${tabContentUrl}${threatAssessmentId}/tabContent`)
        .then(response => {
            if (!response.ok) {
                throw new Error('Risikovurderingen kunne ikke hentes');
            }
            return response.text();
        })
        .then(html => {
            const parsed = new DOMParser().parseFromString(html, 'text/html');

            closeOpenDialogs();
            document.getElementById('content').innerHTML = parsed.getElementById('riskViewContentRoot').innerHTML;
            document.getElementById('riskViewModals').innerHTML = parsed.getElementById('riskViewModalsRoot').innerHTML;

            const pageData = JSON.parse(document.getElementById('riskViewPageData').textContent);
            window.riskId = pageData.riskId;
            window.threatAssessmentReportApprovalStatus = pageData.threatAssessmentReportApprovalStatus;
            window.scaleMap = pageData.scaleMap;
            window.riskScoreColorMap = pageData.riskScoreColorMap;

            window.pageLoaded();
            rebindCreateTaskButton();
            initRelatedTagList();
            initRiskAssessmentTabs();
        });
}

// loadAssessment's content swap removes modal elements from the DOM, so any open modal must be closed first.
// Otherwise Bootstrap never gets to remove its backdrop and the page stays greyed out and locked.
function closeOpenDialogs() {
    document.querySelectorAll('.modal.show').forEach(modal => {
        bootstrap.Modal.getInstance(modal)?.hide();
    });
    document.querySelectorAll('.modal-backdrop').forEach(backdrop => backdrop.remove());
    document.body.classList.remove('modal-open');
    document.body.style.removeProperty('overflow');
    document.body.style.removeProperty('padding-right');

    if (window.Swal?.isVisible()) {
        Swal.close();
    }
}

function rebindCreateTaskButton() {
    const createTaskButton = document.getElementById('createTaskButton');
    if (createTaskButton && window.createTaskService) {
        const relatedId = createTaskButton.dataset.relatedId;
        createTaskButton.addEventListener('click', () => {
            window.createTaskService.show(null, relatedId);
        });
    }
}

function initActionsDropdown(container) {
    container.querySelector('.riskAssessmentEditBtn')?.addEventListener('click', (e) => {
        e.preventDefault();
        editRiskService.showEditDialog(window.riskId);
    });
    container.querySelector('.riskAssessmentCopyBtn')?.addEventListener('click', (e) => {
        e.preventDefault();
        copyRiskService.showCopyDialog(window.riskId);
    });
    container.querySelector('.riskAssessmentDeleteBtn')?.addEventListener('click', (e) => {
        e.preventDefault();
        const deletedId = window.riskId;
        const name = container.querySelector('.nav-link.active')?.textContent.trim();
        const {tabContentUrl, overviewUrl} = container.dataset;
        deleteRiskAssessment(deletedId, name, () => {
            const remainingIds = Array.from(container.querySelectorAll('.nav-link'))
                .map(tab => tab.dataset.threatAssessmentId)
                .filter(id => id !== String(deletedId));
            window.location.href = remainingIds.length > 0 ? `${tabContentUrl}${remainingIds[0]}` : overviewUrl;
        });
    });
}
