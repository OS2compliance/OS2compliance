package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PrecautionEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.entity.Precaution;
import dk.digitalidentity.model.entity.Property;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PrecautionApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	PrecautionEO toEO(Precaution precaution);

	List<PrecautionEO> toEO(List<Precaution> precautions);

	default PageEO<PrecautionEO> toEO(final Page<Precaution> page) {
		return PageEO.<PrecautionEO>builder()
				.content(toEO(page.getContent()))
				.count(page.getNumberOfElements())
				.totalCount(page.getTotalElements())
				.totalPages(page.getTotalPages())
				.page(page.getNumber())
				.build();
	}

	PropertyEO toEO(Property property);
}
