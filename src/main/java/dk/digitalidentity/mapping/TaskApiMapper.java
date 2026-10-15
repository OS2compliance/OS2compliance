package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.SubTaskEO;
import dk.digitalidentity.model.api.TagEO;
import dk.digitalidentity.model.api.TaskDescriptionTemplateEO;
import dk.digitalidentity.model.api.TaskEO;
import dk.digitalidentity.model.api.TaskLinkEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.SubTask;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLink;
import dk.digitalidentity.model.entity.User;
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
public interface TaskApiMapper {

	default OffsetDateTime map(final LocalDateTime value) {
		if (value == null) {
			return null;
		}
		return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
	}

	@Mapping(source = "taskDescriptionTemplate", target = "descriptionTemplate")
	TaskEO toEO(Task task);

	List<TaskEO> toEO(List<Task> tasks);

	default PageEO<TaskEO> toEO(final Page<Task> page) {
		return PageEO.<TaskEO>builder()
				.content(toEO(page.getContent()))
				.count(page.getNumberOfElements())
				.totalCount(page.getTotalElements())
				.totalPages(page.getTotalPages())
				.page(page.getNumber())
				.build();
	}

	@Mapping(source = "caption", target = "name")
	TaskDescriptionTemplateEO toEO(ChoiceValue choiceValue);

	// embedded user references keep the shallow shape, positions/active are only exposed by the users API
	@Mappings({
			@Mapping(target = "active", ignore = true),
			@Mapping(target = "positions", ignore = true)
	})
	UserEO toEO(User user);

	OrganisationUnitEO toEO(OrganisationUnit organisationUnit);

	TaskLinkEO toEO(TaskLink link);

	SubTaskEO toEO(SubTask subTask);

	TagEO toEO(Tag tag);

	PropertyEO toEO(Property property);
}
