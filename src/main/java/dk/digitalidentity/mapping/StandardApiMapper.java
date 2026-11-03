package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.StandardSectionEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.StandardSection;
import dk.digitalidentity.model.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface StandardApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	// The place of the section in the standard belongs to the template section, so the controller fills it in
	@Mappings({
			@Mapping(target = "identifier", ignore = true),
			@Mapping(target = "parentIdentifier", ignore = true),
			@Mapping(target = "number", ignore = true),
			@Mapping(target = "text", ignore = true),
			@Mapping(target = "securityLevel", ignore = true),
			@Mapping(target = "sortKey", ignore = true)
	})
	StandardSectionEO toEO(StandardSection section);

	// embedded user references keep the shallow shape, positions/active are only exposed by the users API
	@Mappings({
			@Mapping(target = "active", ignore = true),
			@Mapping(target = "positions", ignore = true)
	})
	UserEO toEO(User user);

	PropertyEO toEO(Property property);
}
