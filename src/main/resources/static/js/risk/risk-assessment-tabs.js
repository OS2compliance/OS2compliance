import {EditRiskService, CopyRiskService, deleteRiskAssessment} from "./risk-assessment-actions.js";
import initRelatedTagList from "../tags/related-tag-list.js";

const editRiskService = new EditRiskService();
const copyRiskService = new CopyRiskService();

document.addEventListener('DOMContentLoaded', () => initRiskAssessmentTabs());

function initRiskAssessmentTabs() {
    const container = document.getElementById('riskAssessmentTabs');
    if (!container) {
        return;
    }

    initActionsDropdown();
    bindTabClicks();
}

function bindTabClicks() {
    document.querySelectorAll('#riskAssessmentTabs .risk-assessment-nav-tabs .nav-link').forEach(tab => {
        tab.addEventListener('click', () => {
            if (tab.disabled) {
                return;
            }
            switchToAssessment(tab.dataset.threatAssessmentId);
        });
    });
}

function switchToAssessment(threatAssessmentId) {
    const tabContentUrl = document.getElementById('riskAssessmentTabs').dataset.tabContentUrl;

    fetch(`${tabContentUrl}${threatAssessmentId}/tabContent`)
        .then(response => response.text())
        .then(html => {
            const parsed = new DOMParser().parseFromString(html, 'text/html');

            document.getElementById('content').innerHTML = parsed.getElementById('riskViewContentRoot').innerHTML;
            document.getElementById('riskViewModals').innerHTML = parsed.getElementById('riskViewModalsRoot').innerHTML;

            const pageData = JSON.parse(document.getElementById('riskViewPageData').textContent);
            window.riskId = pageData.riskId;
            window.threatAssessmentReportApprovalStatus = pageData.threatAssessmentReportApprovalStatus;
            window.scaleMap = pageData.scaleMap;
            window.riskScoreColorMap = pageData.riskScoreColorMap;

            window.history.pushState({}, '', `/risks/${threatAssessmentId}`);

            window.pageLoaded();
            rebindCreateTaskButton();
            initRelatedTagList();
            initRiskAssessmentTabs();
        })
        .catch(error => toastService.error(error));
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

function initActionsDropdown() {
    document.querySelector('#riskAssessmentTabs .riskAssessmentEditBtn').addEventListener('click', (e) => {
        e.preventDefault();
        editRiskService.showEditDialog(window.riskId);
    });
    document.querySelector('#riskAssessmentTabs .riskAssessmentCopyBtn').addEventListener('click', (e) => {
        e.preventDefault();
        copyRiskService.showCopyDialog(window.riskId);
    });
    document.querySelector('#riskAssessmentTabs .riskAssessmentDeleteBtn').addEventListener('click', (e) => {
        e.preventDefault();
        const deletedId = window.riskId;
        const name = document.querySelector('#riskAssessmentTabs .nav-link.active')?.textContent.trim();
        deleteRiskAssessment(deletedId, name, () => {
            const remainingTabs = Array.from(document.querySelectorAll('#riskAssessmentTabs .nav-link'))
                .map(tab => tab.dataset.threatAssessmentId)
                .filter(id => id != deletedId);
            window.location.href = remainingTabs.length > 0 ? `/risks/${remainingTabs[0]}` : '/risks';
        });
    });
}
