package dk.digitalidentity.service.model;

import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Document;
import dk.digitalidentity.model.entity.User;

import java.time.LocalDate;
import java.util.Collection;

/**
 * What a user states when completing a task or a control.
 *
 * @param completedBy          the user who completed it, who is written on the log
 * @param comment              what was done, required unless the result is that no error was found
 * @param result               the result of a control
 * @param dateOfCompletion     defaults to today
 * @param nextDeadline         overrides the next deadline of a control
 * @param documentLink         a link to the documentation
 * @param document             a document that documents the completion
 * @param completedSubTaskIds  the sub tasks of a one-off task that were completed
 */
public record TaskCompletion(User completedBy, String comment, ChoiceValue result, LocalDate dateOfCompletion,
							 LocalDate nextDeadline, String documentLink, Document document,
							 Collection<Long> completedSubTaskIds) {
}
