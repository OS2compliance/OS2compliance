package dk.digitalidentity.service;

import dk.digitalidentity.dao.EmailTemplateDao;
import dk.digitalidentity.event.EmailEvent;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.EmailTemplate;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.TaskLog;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.EmailTemplateType;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.samlmodule.config.SamlModuleConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link NotifyService}
 */
@SpringBootTest
@ActiveProfiles("test")
@ContextConfiguration(classes = {NotifyService.class, EmailTemplateService.class})
@EnableConfigurationProperties(value = SamlModuleConfiguration.class)
@RecordApplicationEvents
public class NotifyServiceTest {
    @Autowired
    private NotifyService notifyService;
    @Autowired
    private ApplicationEvents events;
    @MockitoBean
    private TaskService taskService;
    @MockitoBean
    private ResponsibleUserViewService responsibleUserViewService;
    @MockitoBean
    private SettingsService settingsService;
    @MockitoBean
    private EmailTemplateDao emailTemplateDao;

    @Test
    public void canSendNotification() {
        // Given
        events.clear();
        final Task dummyTask = createDummyTask();
        doReturn(Optional.of(dummyTask)).when(taskService).findById(any());
        mockDummyTemplate();

        // When
        notifyService.notifyTask(dummyTask.getId());

        // Then
        assertThat(dummyTask.getNotifyResponsible()).isTrue();
        final EmailEvent emailEvent = events.stream(EmailEvent.class)
            .findFirst().orElseGet(() -> fail("Event not received"));
		assertThat(emailEvent.getEmail()).isEqualTo(dummyTask.getResponsibleUsers().stream().findFirst().get().getEmail());
        assertThat(emailEvent.getSubject()).isEqualTo("Deadline Notifikation");
        assertThat(emailEvent.getMessage()).isEqualTo(expectedMessage());
    }

    @Test
    public void willNotSendNotificationMultipleTimes() {
        // Given
        events.clear();
        final Task dummyTask = createDummyTask();
        doReturn(Optional.of(dummyTask)).when(taskService).findById(any());
        mockDummyTemplate();

        // When
        IntStream.of(10).forEach(i -> {
            notifyService.notifyTask(dummyTask.getId());
        });

        // Then
        assertThat(dummyTask.getNotifyResponsible()).isTrue();

        final EmailEvent emailEvent = events.stream(EmailEvent.class)
            .findFirst().orElseGet(() -> fail("Event not received"));
		assertThat(emailEvent.getEmail()).isEqualTo(dummyTask.getResponsibleUsers().stream().findFirst().get().getEmail());
        assertThat(emailEvent.getSubject()).isEqualTo("Deadline Notifikation");
        assertThat(emailEvent.getMessage()).isEqualTo(expectedMessage());
    }

    @Test
    public void willNotNotifyTaskThatAreDone() {
        // Given
        events.clear();
        final Task dummyTask = createDummyTask();
        dummyTask.setTaskType(TaskType.TASK);
        dummyTask.getLogs().add(new TaskLog());
        doReturn(Optional.of(dummyTask)).when(taskService).findById(any());
        doReturn(true).when(taskService).isTaskDone(any());

        // When
        notifyService.notifyTask(dummyTask.getId());

        // Then
        assertThat(events.stream().toArray()).isEmpty();
    }


    @Test
    public void inactiveAssetMailIsSentOncePerResponsibleWithTheirTasks() {
        events.clear();
        final User anna = User.builder().uuid("anna").name("Anna").email("anna@null").build();
        final User bo = User.builder().uuid("bo").name("Bo").email("bo@null").build();
        final User noMail = User.builder().uuid("nomail").name("Uden Mail").build();
        final Task first = inactiveAssetTask(1L, "Første <opgave>", Set.of(anna));
        final Task second = inactiveAssetTask(2L, "Anden opgave", Set.of(anna, bo));
        final Task third = inactiveAssetTask(3L, "Tredje opgave", Set.of(noMail));
        mockInactiveAssetTemplate(true);

        notifyService.notifyResponsiblesAboutInactiveAsset(inactiveAsset(), List.of(first, second, third));

        final List<EmailEvent> mails = events.stream(EmailEvent.class).toList();
        assertThat(mails).extracting(EmailEvent::getEmail).containsExactlyInAnyOrder("anna@null", "bo@null");

        final EmailEvent annaMail = mails.stream().filter(m -> m.getEmail().equals("anna@null")).findFirst().orElseThrow();
        assertThat(annaMail.getSubject()).isEqualTo("Aktivet Gammelt system er gjort inaktivt");
        assertThat(annaMail.getMessage())
            .contains("Kære Anna")
            .contains("Første &lt;opgave&gt;")
            .contains("<a href=\"https://os2compliance:8343/tasks/1\">")
            .contains("Anden opgave")
            .contains(LocalDate.now().plusDays(5).format(DateTimeFormatter.ofPattern("dd-MM-yyyy")))
            .contains("<a href=\"https://os2compliance:8343/assets/7\">")
            .doesNotContain("Tredje opgave");

        final EmailEvent boMail = mails.stream().filter(m -> m.getEmail().equals("bo@null")).findFirst().orElseThrow();
        assertThat(boMail.getMessage()).contains("Anden opgave").doesNotContain("tasks/1\"");
    }

    @Test
    public void inactiveAssetMailIsNotSentWhenTheTemplateIsDisabled() {
        events.clear();
        final User anna = User.builder().uuid("anna").name("Anna").email("anna@null").build();
        mockInactiveAssetTemplate(false);

        notifyService.notifyResponsiblesAboutInactiveAsset(inactiveAsset(), List.of(inactiveAssetTask(1L, "Opgave", Set.of(anna))));

        assertThat(events.stream(EmailEvent.class)).isEmpty();
    }

    private void mockInactiveAssetTemplate(final boolean enabled) {
        final EmailTemplate template = new EmailTemplate();
        template.setEnabled(enabled);
        template.setTemplateType(EmailTemplateType.ASSET_INACTIVATED_TASKS);
        template.setTitle("Aktivet {objekt} er gjort inaktivt");
        template.setMessage("<p>Kære {modtager}</p>{opgaver}<p>{link}</p>");
        doReturn(template).when(emailTemplateDao).findByTemplateType(EmailTemplateType.ASSET_INACTIVATED_TASKS);
    }

    private static Asset inactiveAsset() {
        final Asset asset = new Asset();
        asset.setId(7L);
        asset.setName("Gammelt system");
        return asset;
    }

    private static Task inactiveAssetTask(final long id, final String name, final Set<User> responsible) {
        final Task task = new Task();
        task.setId(id);
        task.setName(name);
        task.setNextDeadline(LocalDate.now().plusDays(5));
        task.setResponsibleUsers(responsible);
        return task;
    }

    private void mockDummyTemplate() {
        final EmailTemplate dummyTemplate = new EmailTemplate();
        dummyTemplate.setEnabled(true);
        dummyTemplate.setTitle("Deadline Notifikation");
        dummyTemplate.setMessage("Din opgave opgave navn har deadline om {dage} dag(e).\n" +
            "     Du kan finde opgaven her: {link}");
        doReturn(dummyTemplate).when(emailTemplateDao).findByTemplateType(any());
    }

    private static String expectedMessage() {
        return "Din opgave opgave navn har deadline om " + ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.now().plusDays(5)) + " dag(e).\n" +
            "     Du kan finde opgaven her: <a href=\"https://os2compliance:8343/tasks/1\">https://os2compliance:8343/tasks/1</a>";
    }

    private static Task createDummyTask() {
        final Task t = new Task();
        t.setId(1L);
        t.setName("opgave navn");
        t.setNextDeadline(LocalDate.now().plusDays(5));
        t.setResponsibleUsers(Set.of(User.builder()
                .name("Test Testrup")
                .email("dev@null")
            .build()));
        return t;
    }

}
