package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.RiskThreatEO;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RiskThreatApiMapper {

	// The description of the threat belongs to the catalog or the custom threat, so the controller fills it in
	@Mappings({
			@Mapping(target = "catalogThreatIdentifier", ignore = true),
			@Mapping(target = "customThreatId", ignore = true),
			@Mapping(target = "catalogIdentifier", ignore = true),
			@Mapping(target = "threatType", ignore = true),
			@Mapping(target = "description", ignore = true),
			@Mapping(target = "sortKey", ignore = true),
			@Mapping(target = "precautionIds", ignore = true)
	})
	RiskThreatEO toEO(ThreatAssessmentResponse response);
}
