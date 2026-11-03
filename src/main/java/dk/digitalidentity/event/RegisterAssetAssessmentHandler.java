package dk.digitalidentity.event;

import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.service.RegisterAssetAssessmentService;
import dk.digitalidentity.service.RelationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RegisterAssetAssessmentHandler {
    private final RegisterAssetAssessmentService registerAssetAssessmentService;
    private final RelationService relationService;

    @Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleThreatAssessmentUpdated(final ThreatAssessmentUpdatedEvent event) {
        registerAssetAssessmentService.updateAllRelatedToThreatAssessment(event.getThreatAssessmentId());
    }

    @Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleRelationAddedEvent(final RelationAddedEvent event) {
        handleRelationEvent(event.getRelationId());
    }

    @Async
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleRelationUpdatedEvent(final RelationUpdatedEvent event) {
        handleRelationEvent(event.getRelationId());
    }

    private void handleRelationEvent(final Long relationId) {
        relationService.findRelationById(relationId)
            .filter(r -> (r.getRelationAType() == RelationType.ASSET && r.getRelationBType() == RelationType.REGISTER) ||
                (r.getRelationBType() == RelationType.ASSET && r.getRelationAType() == RelationType.REGISTER))
            .map(r -> r.getRelationAType() == RelationType.REGISTER ? r.getRelationAId() : r.getRelationBId())
            .ifPresent(registerAssetAssessmentService::updateAssetAssessment);
    }

}
