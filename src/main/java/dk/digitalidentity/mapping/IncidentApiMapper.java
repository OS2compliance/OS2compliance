package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.IncidentEO;
import dk.digitalidentity.model.api.IncidentFieldEO;
import dk.digitalidentity.model.api.IncidentResponseEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.IncidentField;
import dk.digitalidentity.model.entity.IncidentFieldResponse;
import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface IncidentApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	IncidentEO toEO(Incident incident);

	List<IncidentEO> toEO(List<Incident> incidents);

	default PageEO<IncidentEO> toEO(final Page<Incident> page) {
		return PageEO.<IncidentEO>builder()
				.content(toEO(page.getContent()))
				.count(page.getNumberOfElements())
				.totalCount(page.getTotalElements())
				.totalPages(page.getTotalPages())
				.page(page.getNumber())
				.build();
	}

	@Mappings({
			@Mapping(source = "incidentField.id", target = "fieldId"),
			@Mapping(source = "incidentType", target = "type"),
			@Mapping(source = "incidentField.obligatoryAnswer", target = "obligatoryAnswer"),
			@Mapping(source = "answerElementIds", target = "answerElements"),
			@Mapping(source = "answerChoiceValues", target = "answerChoices")
	})
	IncidentResponseEO toEO(IncidentFieldResponse response);

	@Mapping(source = "incidentType", target = "type")
	IncidentFieldEO toEO(IncidentField field);

	List<IncidentFieldEO> toFieldEOs(List<IncidentField> fields);

	// The answers are stored in no particular order, but the form shows them by question order
	@AfterMapping
	default void sortResponses(@MappingTarget final IncidentEO incident) {
		if (incident.getResponses() != null) {
			incident.getResponses().sort(Comparator.comparingLong(IncidentResponseEO::getSortKey));
		}
	}
}
