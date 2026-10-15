package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.AssetReferenceEO;
import dk.digitalidentity.model.api.DpiaEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.TagEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DpiaApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	@Mappings({
			@Mapping(source = "checks", target = "qualityChecks"),
			@Mapping(source = "dpiaScreening.conclusion", target = "screeningConclusion")
	})
	DpiaEO toEO(DPIA dpia);

	List<DpiaEO> toEO(List<DPIA> dpias);

	default PageEO<DpiaEO> toEO(final Page<DPIA> page) {
		return PageEO.<DpiaEO>builder()
				.content(toEO(page.getContent()))
				.count(page.getNumberOfElements())
				.totalCount(page.getTotalElements())
				.totalPages(page.getTotalPages())
				.page(page.getNumber())
				.build();
	}

	// Deleted assets stay on the DPIA, but are not shown
	default List<AssetReferenceEO> toAssetReferences(final List<Asset> assets) {
		return assets.stream().filter(asset -> !asset.isDeleted()).map(this::toEO).toList();
	}

	AssetReferenceEO toEO(Asset asset);

	// The ids of the risk assessments are stored as a comma separated string
	default List<Long> toIds(final String commaSeparated) {
		if (commaSeparated == null || commaSeparated.isBlank()) {
			return new ArrayList<>();
		}
		return Arrays.stream(commaSeparated.split(","))
				.map(String::trim)
				.filter(id -> !id.isEmpty())
				.map(Long::valueOf)
				.toList();
	}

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
