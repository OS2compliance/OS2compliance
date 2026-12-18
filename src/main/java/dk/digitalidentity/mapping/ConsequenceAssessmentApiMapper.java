package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.ConsequenceAssessmentColumnEO;
import dk.digitalidentity.model.api.ConsequenceAssessmentEO;
import dk.digitalidentity.model.entity.ConsequenceAssessment;
import dk.digitalidentity.model.entity.OrganisationAssessmentColumn;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ConsequenceAssessmentApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	@Mapping(source = "organisationAssessmentColumns", target = "organisationColumns")
	ConsequenceAssessmentEO toEO(ConsequenceAssessment consequenceAssessment);

	@Mappings({
			@Mapping(source = "choiceValue.identifier", target = "identifier"),
			@Mapping(source = "choiceValue.caption", target = "name")
	})
	ConsequenceAssessmentColumnEO toEO(OrganisationAssessmentColumn column);
}
