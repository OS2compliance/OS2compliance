import {EditRiskService, CopyRiskService, deleteRiskAssessment} from "./risk-assessment-actions.js";

const editRiskService = new EditRiskService(true);
const copyRiskService = new CopyRiskService();

document.addEventListener('DOMContentLoaded', () => {
    const actions = document.getElementById('riskActions');
    if (!actions) {
        return;
    }

    actions.addEventListener('click', (e) => handleActionClick(e, actions.dataset));
});

function handleActionClick(e, {riskId, riskName, overviewUrl}) {
    const action = e.target.closest('[data-risk-action]')?.dataset.riskAction;
    if (!action) {
        return;
    }

    e.preventDefault();

    if (action === 'edit') {
        editRiskService.showEditDialog(riskId);
    } else if (action === 'copy') {
        copyRiskService.showCopyDialog(riskId);
    } else if (action === 'delete') {
        deleteRiskAssessment(riskId, riskName, () => {
            window.location.href = overviewUrl;
        });
    }
}
