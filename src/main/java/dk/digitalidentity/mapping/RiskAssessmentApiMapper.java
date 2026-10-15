package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.RiskAssessmentEO;
import dk.digitalidentity.model.api.TagEO;
import dk.digitalidentity.model.api.ThreatCatalogReferenceEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RiskAssessmentApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	// What the assessment is about is stored as relations, so the controller fills it in
	@Mappings({
			@Mapping(source = "threatAssessmentType", target = "type"),
			@Mapping(target = "assets", ignore = true),
			@Mapping(target = "register", ignore = true),
			@Mapping(target = "supplier", ignore = true)
	})
	RiskAssessmentEO toEO(ThreatAssessment assessment);

	ThreatCatalogReferenceEO toEO(ThreatCatalog catalog);

	// embedded user references keep the shallow shape, positions/active are only exposed by the users API
	@Mappings({
			@Mapping(target = "active", ignore = true),
			@Mapping(target = "positions", ignore = true)
	})
	UserEO toEO(User user);

	OrganisationUnitEO toEO(OrganisationUnit organisationUnit);

	TagEO toEO(Tag tag);

	PropertyEO toEO(Property property);
}
