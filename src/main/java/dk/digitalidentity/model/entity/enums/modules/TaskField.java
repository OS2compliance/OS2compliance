package dk.digitalidentity.model.entity.enums.modules;

import dk.digitalidentity.model.entity.interfaces.ConfigurableField;
import lombok.Getter;

/**
 * Configurable fields on the task detail page and its completion dialog.
 * <p>
 * Grid column ids: columns without an explicit id get one from gridjs, derived from the column name with the
 * first word lower cased ("Afdeling" -> "afdeling"). Excel fields are field names on TaskDTO.
 * <p>
 * Left out: the task type is shown read only, and "Udført af" is filled in by the solution.
 */
@Getter
public enum TaskField implements ConfigurableField {
	// Opgave
	// the responsible users may edit and complete the task (TaskService.isResponsibleFor)
	RESPONSIBLE_USERS(Group.TASK, "responsibleUsers", "Ansvarlig", FieldLock.ACCESS, "ansvarlig", "responsibleNames"),
	RESPONSIBLE_OU(Group.TASK, "responsibleOu", "Ansvarlig afdeling", null, "afdeling", "responsibleOU"),
	DEPARTMENT(Group.TASK, "department", "Forvaltning", null, null, null),
	START_DATE(Group.TASK, "startDate", "Startdato", FieldLock.REQUIRED, "startdato", "startDate"),
	NEXT_DEADLINE(Group.TASK, "nextDeadline", "Deadline", FieldLock.DRIVES_TASKS, "slutdato", "nextDeadline"),
	REPETITION(Group.TASK, "repetition", "Gentagelse", FieldLock.DRIVES_TASKS, "gentages", "taskRepetition"),
	DESCRIPTION(Group.TASK, "description", "Beskrivelse", null, null, null),
	DESCRIPTION_TEMPLATE(Group.TASK, "taskDescriptionTemplate", "Opgavebeskrivelses-skabelon", null, null, null),
	SUB_TASKS(Group.TASK, "subTasks", "Underopgaver (også checklisten ved udførsel)", null, null, null),
	LINKS(Group.TASK, "links", "Links", null, null, null),
	NOTIFY_RESPONSIBLE(Group.TASK, "notifyResponsible", "Send mail til ansvarlig", null, null, null),
	INCLUDE_IN_REPORT(Group.TASK, "includeInReport", "Skal indgå i årshjul", null, null, null),
	IN_PROGRESS(Group.TASK, "inProgress", "Igangværende", null, null, null),
	NOTE(Group.TASK, "note", "Note", null, null, null),
	NOTIFICATION_REMINDERS(Group.TASK, "notificationReminders", "Tilpasset afsendelse af e-mail påmindelse", null, null, null),

	// Udførsel - asked for in the completion dialog and shown on a completed task
	// the result is the task's result in the overview (TaskMapper)
	COMPLETION_RESULT(Group.COMPLETION, "completionResult", "Resultat", FieldLock.CALCULATION, "resultat", null),
	COMPLETION_COMMENT(Group.COMPLETION, "completionComment", "Kommentar til udførsel", FieldLock.REQUIRED, null, null),
	COMPLETION_DATE(Group.COMPLETION, "completionDate", "Dato for udførsel", FieldLock.REQUIRED, null, null),
	COMPLETION_DOCUMENTATION_LINK(Group.COMPLETION, "completionDocumentationLink", "Link til dokumentation", null, null, null),
	COMPLETION_DOCUMENT_RELATION(Group.COMPLETION, "completionDocumentRelation", "Relation til dokument", null, null, null);

	/** The groups on the settings page. */
	private static final class Group {
		static final String TASK = "Opgave";
		static final String COMPLETION = "Udførsel";
	}

	private final String group;
	private final String key;
	private final String label;
	private final FieldLock lock;
	private final String gridColumnId;
	private final String excelField;

	TaskField(String group, String key, String label, FieldLock lock, String gridColumnId, String excelField) {
		this.group = group; this.key = key; this.label = label; this.lock = lock;
		this.gridColumnId = gridColumnId; this.excelField = excelField;
	}
}
