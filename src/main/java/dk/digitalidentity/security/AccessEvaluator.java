package dk.digitalidentity.security;

import dk.digitalidentity.dao.RelatableDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Relatable;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.DocumentService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import lombok.RequiredArgsConstructor;
import org.hibernate.Hibernate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Convencience component for checking access permissions from Thymeleaf.
 * Each containing methods checks if user has access permission for a specific section
 */
@Component("accessEvaluator")
@RequiredArgsConstructor
public class AccessEvaluator {
	private final RelatableDao relatableDao;
	private final AssetService assetService;
	private final RegisterService registerService;
	private final DocumentService documentService;
	private final DPIAService dpiaService;
	private final TaskService taskService;
	private final ThreatAssessmentService threatAssessmentService;
	
	/**
	 * True if the user has the section for the module the given relation type belongs to
	 */
	public boolean canAccess(final RelationType type) {
		return SecurityUtil.hasSectionFor(type);
	}

	/**
	 * True if the user may open the detail page of the given entity: they need the module, and without read-all they
	 * must be responsible for the entity (the same rules the detail pages enforce). Use this to decide whether a link
	 * is shown as a link or as plain text.
	 */
	@Transactional(readOnly = true)
	public boolean canOpen(final RelationType type, final Long id) {
		if (type == null || !SecurityUtil.hasSectionFor(type)) {
			return false;
		}
		if (SecurityUtil.isOperationAllowed(Roles.READ_ALL)) {
			return true;
		}
		if (type == RelationType.INCIDENT) {
			// incident pages require read-all
			return false;
		}
		if (id == null) {
			return true;
		}
		return relatableDao.findById(id).map(r -> isResponsibleFor((Relatable) Hibernate.unproxy(r))).orElse(false);
	}

	private boolean isResponsibleFor(final Relatable relatable) {
		return switch (relatable) {
			case Asset asset -> assetService.isOwning(asset);
			case Register register -> registerService.isResponsibleFor(register);
			case Document document -> documentService.isResponsibleFor(document);
			case DPIA dpia -> dpiaService.isResponsibleFor(dpia);
			case Task task -> taskService.isResponsibleFor(task);
			case ThreatAssessment threatAssessment -> threatAssessmentService.isResponsibleFor(threatAssessment);
			default -> true;
		};
	}

	public boolean canCreateAnalysis() {
		return SecurityUtil.canCreateAnalysis();
	}

	public boolean admin() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_ADMIN));
	}

	public boolean asset() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_ASSET));
	}

	public boolean configuration() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_CONFIGURATION));
	}

	public boolean incident() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_INCIDENT));
	}

	public boolean dashboard() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DASHBOARD));
	}

	public boolean dbs() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DBS));
	}

	public boolean dpia() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DPIA));
	}

	public boolean settings() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_SETTINGS));
	}

	public boolean document() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_DOCUMENT));
	}

	public boolean register() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_REGISTER));
	}

	public boolean report() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_REPORT));
	}

	public boolean risk() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_RISK_ASSESSMENT));
	}

	public boolean standard() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_STANDARD));
	}

	public boolean supplier() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_SUPPLIER));
	}

	public boolean task() {
		return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(Roles.SECTION_TASK));
	}
}
