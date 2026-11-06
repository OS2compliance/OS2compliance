package dk.digitalidentity.service.model;

import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.NotificationSetting;
import dk.digitalidentity.model.entity.enums.TaskRepetition;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * What a user states when creating or updating a task or a control. The references are already looked up.
 *
 * @param name                  null keeps the name when updating
 * @param startDate             defaults to today
 * @param repetition            only used by controls
 * @param descriptionTemplate   a chosen template locks the description of the task
 * @param description           the description of the task itself, not used when a template is chosen
 * @param note                  only kept while the task is in progress
 * @param links                 blank URLs are skipped
 * @param subTasks              blank names are skipped
 * @param tags                  null leaves the tags as they are, a list replaces them
 */
public record TaskInput(String name, Collection<User> responsibleUsers, OrganisationUnit responsibleOu,
						OrganisationUnit department, LocalDate startDate, LocalDate nextDeadline,
						TaskRepetition repetition, ChoiceValue descriptionTemplate, String description,
						Boolean notifyResponsible, Boolean includeInReport, Boolean inProgress, String note,
						Collection<NotificationSetting> notificationReminders, List<LinkInput> links,
						List<SubTaskInput> subTasks, Collection<Tag> tags) {

	public record LinkInput(String url, String name) {
	}

	public record SubTaskInput(String name, boolean completed) {
	}
}
