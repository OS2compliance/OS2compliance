package dk.digitalidentity.service;

import dk.digitalidentity.Constants;
import dk.digitalidentity.event.EmailEvent;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.EmailTemplate;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.EmailTemplatePlaceholder;
import dk.digitalidentity.model.entity.enums.EmailTemplateType;
import dk.digitalidentity.model.entity.view.ResponsibleUserView;
import dk.digitalidentity.samlmodule.config.SamlModuleConfiguration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotifyService {
    private final SamlModuleConfiguration diSamlConfiguration;
    private final TaskService taskService;
    private final ApplicationEventPublisher eventPublisher;
    private final ResponsibleUserViewService responsibleUserViewService;
    private final SettingsService settingsService;
    private final EmailTemplateService emailTemplateService;

	@Transactional
	public void notifyTask(final Long taskId) {
		final Task task = taskService.findById(taskId)
				.orElseThrow(() -> new IllegalArgumentException("Task with id: " + taskId + " not found"));

		if (taskService.isTaskDone(task)) {
			return;
		}

		EmailTemplate template = emailTemplateService.findByTemplateType(EmailTemplateType.TASK_REMINDER);
		if (!template.isEnabled()) {
			log.info("Email template with type {} is disabled. Email was not sent.", template.getTemplateType());
			return;
		}

		if (task.getResponsibleUsers().isEmpty()) {
			boolean isDbsOversightTask = task.getProperties().stream()
					.anyMatch(p -> Constants.ASSOCIATED_INSPECTION_PROPERTY.equals(p.getKey()));
			if (isDbsOversightTask) {
				String recipientEmail = settingsService.getString(
						Constants.DBS_OVERSIGHT_RECIPIENT_SETTING, "");
				if (!recipientEmail.isEmpty() && !recipientEmail.startsWith("ROLE:")) {
					sendTaskEmail(template, task, recipientEmail, recipientEmail);
				}
			}
			return;
		}

		for (User responsibleUser : task.getResponsibleUsers()) {
			sendTaskEmail(template, task, responsibleUser.getName(), responsibleUser.getEmail());
		}
	}

	public void notifyTaskResponsible(final Task task) {
		if (task.getNotifyResponsible() == null || !task.getNotifyResponsible() || task.getResponsibleUsers().isEmpty()) {
			return;
		}
		EmailTemplate template = emailTemplateService.findByTemplateType(EmailTemplateType.TASK_RESPONSIBLE);
		if (!template.isEnabled()) {
			log.info("Email template with type {} is disabled. Email was not sent.", template.getTemplateType());
			return;
		}
		for (User responsibleUser : task.getResponsibleUsers()) {
			if (StringUtils.hasLength(responsibleUser.getEmail())) {
				sendTaskEmail(template, task, responsibleUser.getName(), responsibleUser.getEmail());
			}
		}
	}

	public void notifyOversightByEmail(Task task, String email) {
		EmailTemplate template = emailTemplateService.findByTemplateType(EmailTemplateType.TASK_RESPONSIBLE);
		if (!template.isEnabled()) {
			log.info("Email template with type {} is disabled. Email was not sent.", template.getTemplateType());
			return;
		}
		sendTaskEmail(template, task, email, email);
	}

    public void notifyAboutInactiveUsers(Set<String> newlyInactiveUuids) {
        if (!newlyInactiveUuids.isEmpty()) {
            String email = settingsService.getString("inactiveResponsibleEmail", null);
            if (StringUtils.hasLength(email)) {
                List<ResponsibleUserView> responsibleUsers = responsibleUserViewService.findAllIn(newlyInactiveUuids);
                if (!responsibleUsers.isEmpty()) {
                    EmailTemplate template = emailTemplateService.findByTemplateType(EmailTemplateType.INACTIVE_USERS);
                    if (template.isEnabled()) {
                        final String baseUrl = diSamlConfiguration.getSp().getBaseUrl();
                        final String url = baseUrl + "/admin/inactive";
                        final String link = "<a href=\"" + url + "\">" + url + "</a>";
                        String userList = "<ul>";

                        for (ResponsibleUserView responsibleUser : responsibleUsers) {
                            userList += "<li>" + responsibleUser.getName() + "(" + responsibleUser.getUserId() + ")</li>";
                        }

                        userList += "</ul>";

                        String title = template.getTitle();
                        title = title.replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link);
                        title = title.replace(EmailTemplatePlaceholder.USER_LIST.getPlaceholder(), userList);
                        String message = template.getMessage();
                        message = message.replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link);
                        message = message.replace(EmailTemplatePlaceholder.USER_LIST.getPlaceholder(), userList);
                        eventPublisher.publishEvent(EmailEvent.builder()
                            .message(message)
                            .subject(title)
                            .email(email)
							.templateType(template.getTemplateType())
                            .build());
                    } else {
                        log.info("Email template with type " + template.getTemplateType() + " is disabled. Email was not sent.");
                    }
                }
            }
        }
    }

    public void notifyAssetSystemCreated(Asset asset) {
        notifyAssetSyncEvent(asset, ZonedDateTime.now(), EmailTemplateType.ASSET_SYSTEM_CREATED,
            Constants.ASSET_SYNC_NOTIFY_ON_CREATED);
    }

    public void notifyAssetSystemDeactivated(Asset asset) {
        notifyAssetSyncEvent(asset, ZonedDateTime.now(), EmailTemplateType.ASSET_SYSTEM_DEACTIVATED,
            Constants.ASSET_SYNC_NOTIFY_ON_DEACTIVATED);
    }

    private void notifyAssetSyncEvent(Asset asset, ZonedDateTime eventTime, EmailTemplateType templateType, String notifyToggleSettingKey) {
        if (!settingsService.getBoolean(notifyToggleSettingKey, false)) {
            return;
        }
        String email = settingsService.getString(Constants.ASSET_SYNC_NOTIFICATION_RECIPIENT_EMAIL, null);
        if (!StringUtils.hasLength(email)) {
            return;
        }
        EmailTemplate template = emailTemplateService.findByTemplateType(templateType);
        if (!template.isEnabled()) {
            log.info("Email template with type {} is disabled. Email was not sent.", template.getTemplateType());
            return;
        }

        String sourceId = asset.getProperties().stream()
            .filter(p -> KitosConstants.KITOS_UUID_PROPERTY_KEY.equals(p.getKey())
                || KitosConstants.X_KITOS_USAGE_UUID_PROPERTY_KEY.equals(p.getKey()))
            .map(p -> p.getValue())
            .findFirst()
            .orElse("");
        final String baseUrl = diSamlConfiguration.getSp().getBaseUrl();
        final String url = baseUrl + "/assets/" + asset.getId();
        final String link = "<a href=\"" + url + "\">" + url + "</a>";
        final String eventTimeText = eventTime.format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"));

        String title = template.getTitle()
            .replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), asset.getName())
            .replace(EmailTemplatePlaceholder.SOURCE_ID_PLACEHOLDER.getPlaceholder(), sourceId)
            .replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link)
            .replace(EmailTemplatePlaceholder.EVENT_TIME_PLACEHOLDER.getPlaceholder(), eventTimeText);

        String message = template.getMessage()
            .replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), asset.getName())
            .replace(EmailTemplatePlaceholder.SOURCE_ID_PLACEHOLDER.getPlaceholder(), sourceId)
            .replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link)
            .replace(EmailTemplatePlaceholder.EVENT_TIME_PLACEHOLDER.getPlaceholder(), eventTimeText);

        eventPublisher.publishEvent(EmailEvent.builder()
            .message(message)
            .subject(title)
            .email(email)
            .templateType(template.getTemplateType())
            .build());
    }

    public void notifyResponsiblesAboutInactiveAsset(final Asset asset, final List<Task> openTasks) {
        final EmailTemplate template = emailTemplateService.findByTemplateType(EmailTemplateType.ASSET_INACTIVATED_TASKS);
        if (!template.isEnabled()) {
            log.info("Email template with type {} is disabled. Email was not sent.", template.getTemplateType());
            return;
        }

        final Map<String, User> responsibleByUuid = new LinkedHashMap<>();
        final Map<String, List<Task>> tasksByResponsible = new LinkedHashMap<>();
        for (final Task task : openTasks) {
            for (final User responsibleUser : task.getResponsibleUsers()) {
                if (StringUtils.hasLength(responsibleUser.getEmail())) {
                    responsibleByUuid.putIfAbsent(responsibleUser.getUuid(), responsibleUser);
                    tasksByResponsible.computeIfAbsent(responsibleUser.getUuid(), uuid -> new ArrayList<>()).add(task);
                }
            }
        }

        final String baseUrl = diSamlConfiguration.getSp().getBaseUrl();
        final String assetUrl = baseUrl + "/assets/" + asset.getId();
        final String assetLink = "<a href=\"" + assetUrl + "\">" + assetUrl + "</a>";
        final String assetName = HtmlUtils.htmlEscape(asset.getName(), "UTF-8");

        tasksByResponsible.forEach((uuid, tasks) -> {
            final User user = responsibleByUuid.get(uuid);
            final String taskList = buildTaskList(baseUrl, tasks);
            final String name = user.getName() == null ? "" : user.getName();
            final String receiver = HtmlUtils.htmlEscape(name, "UTF-8");

            final String title = template.getTitle()
                .replace(EmailTemplatePlaceholder.RECEIVER_PLACEHOLDER.getPlaceholder(), name)
                .replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), asset.getName())
                .replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), assetUrl)
                .replace(EmailTemplatePlaceholder.TASK_LIST.getPlaceholder(), "");

            final String message = template.getMessage()
                .replace(EmailTemplatePlaceholder.RECEIVER_PLACEHOLDER.getPlaceholder(), receiver)
                .replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), assetName)
                .replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), assetLink)
                .replace(EmailTemplatePlaceholder.TASK_LIST.getPlaceholder(), taskList);

            eventPublisher.publishEvent(EmailEvent.builder()
                .message(message)
                .subject(title)
                .email(user.getEmail())
                .templateType(template.getTemplateType())
                .build());
        });
    }

    private static String buildTaskList(final String baseUrl, final List<Task> tasks) {
        final DateTimeFormatter deadlineFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy");
        final StringBuilder list = new StringBuilder("<ul>");
        for (final Task task : tasks) {
            final String url = baseUrl + "/tasks/" + task.getId();
            final String deadline = task.getNextDeadline() == null ? "ingen deadline" : task.getNextDeadline().format(deadlineFormat);
            list.append("<li><a href=\"").append(url).append("\">")
                .append(HtmlUtils.htmlEscape(task.getName(), "UTF-8"))
                .append("</a> - deadline ").append(deadline)
                .append("</li>");
        }
        return list.append("</ul>").toString();
    }

	private void sendTaskEmail(EmailTemplate template, Task task, String recipientName, String recipientEmail) {
		final String baseUrl = diSamlConfiguration.getSp().getBaseUrl();
		final String url = baseUrl + "/tasks/" + task.getId();
		final String link = "<a href=\"" + url + "\">" + url + "</a>";
		final long days = ChronoUnit.DAYS.between(LocalDate.now(), task.getNextDeadline());

		String title = template.getTitle()
				.replace(EmailTemplatePlaceholder.RECEIVER_PLACEHOLDER.getPlaceholder(), recipientName)
				.replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), task.getName())
				.replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link)
				.replace(EmailTemplatePlaceholder.DAYS_TILL_DEADLINE.getPlaceholder(), Long.toString(days));

		String message = template.getMessage()
				.replace(EmailTemplatePlaceholder.RECEIVER_PLACEHOLDER.getPlaceholder(), recipientName)
				.replace(EmailTemplatePlaceholder.OBJECT_PLACEHOLDER.getPlaceholder(), task.getName())
				.replace(EmailTemplatePlaceholder.LINK_PLACEHOLDER.getPlaceholder(), link)
				.replace(EmailTemplatePlaceholder.DAYS_TILL_DEADLINE.getPlaceholder(), Long.toString(days));

		eventPublisher.publishEvent(EmailEvent.builder()
				.message(message)
				.subject(title)
				.email(recipientEmail)
				.templateType(template.getTemplateType())
				.build());
	}
}
