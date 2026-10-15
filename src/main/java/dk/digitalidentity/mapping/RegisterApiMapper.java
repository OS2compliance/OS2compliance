package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.ChoiceValueEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.RegisterEO;
import dk.digitalidentity.model.api.TagEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.kle.KLEGroup;
import dk.digitalidentity.model.entity.kle.KLELegalReference;
import dk.digitalidentity.model.entity.kle.KLEMainGroup;
import dk.digitalidentity.model.entity.kle.KLESubject;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RegisterApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	@Mapping(source = "relevantKLELegalReferences", target = "relevantLegalReferences")
	RegisterEO toEO(Register register);

	List<RegisterEO> toEO(List<Register> registers);

	default PageEO<RegisterEO> toEO(final Page<Register> page) {
		return PageEO.<RegisterEO>builder()
				.content(toEO(page.getContent()))
				.count(page.getNumberOfElements())
				.totalCount(page.getTotalElements())
				.totalPages(page.getTotalPages())
				.page(page.getNumber())
				.build();
	}

	@Mapping(source = "caption", target = "name")
	ChoiceValueEO toEO(ChoiceValue choiceValue);

	// embedded user references keep the shallow shape, positions/active are only exposed by the users API
	@Mappings({
			@Mapping(target = "active", ignore = true),
			@Mapping(target = "positions", ignore = true)
	})
	UserEO toEO(User user);

	OrganisationUnitEO toEO(OrganisationUnit organisationUnit);

	TagEO toEO(Tag tag);

	PropertyEO toEO(Property property);

	default String toNumber(final KLEMainGroup mainGroup) {
		return mainGroup.getMainGroupNumber();
	}

	default String toNumber(final KLEGroup group) {
		return group.getGroupNumber();
	}

	default String toNumber(final KLESubject subject) {
		return subject.getSubjectNumber();
	}

	default String toNumber(final KLELegalReference legalReference) {
		return legalReference.getAccessionNumber();
	}
}
