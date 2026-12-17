package dk.digitalidentity.integration.dbs;

import dk.digitalidentity.model.entity.DBSAsset;
import dk.digitalidentity.model.entity.DBSOversight;
import dk.digitalidentity.model.entity.DBSSupplier;
import dk.digitalidentity.model.entity.Relation;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.enums.RelationType;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.service.RelationService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.tag.TagService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static dk.digitalidentity.Constants.DBS_TASK_NAME_MARKER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DBSServiceTagOpenTasksTest {
	private static final String AUDIT_NAME = "Tilsyn 2026";

	@Mock
	private RelationService relationService;
	@Mock
	private TaskService taskService;
	@Mock
	private TagService tagService;

	@InjectMocks
	private DBSService dbsService;

	@Test
	void tagOpenTasksListing_tagsOnlyOpenTasksThatListTheOversight() {
		// Given - opgaverne ligger på et andet af leverandørens systemer end auditens eget
		DBSAsset dbsAsset = new DBSAsset();
		dbsAsset.setId(300L);
		DBSAsset auditSystem = new DBSAsset();
		auditSystem.setId(301L);
		DBSSupplier supplier = new DBSSupplier();
		supplier.getAssets().add(dbsAsset);
		supplier.getAssets().add(auditSystem);
		DBSOversight oversight = new DBSOversight();
		oversight.setName(AUDIT_NAME);
		oversight.setSupplier(supplier);
		oversight.getAssets().add(auditSystem);
		oversight.getComplianceTypes().add("NIS 2");
		when(relationService.findRelatedToWithType(auditSystem, RelationType.TASK)).thenReturn(List.of());

		Task listing = dbsTask(1L, "Følgende filer kan findes på DBS-portalen:\n - " + AUDIT_NAME);
		Task notListing = dbsTask(2L, "Følgende filer kan findes på DBS-portalen:\n - Tilsyn 2025");
		Task done = dbsTask(3L, "Følgende filer kan findes på DBS-portalen:\n - " + AUDIT_NAME);
		when(relationService.findRelatedToWithType(dbsAsset, RelationType.TASK))
				.thenReturn(List.of(taskRelation(listing), taskRelation(notListing), taskRelation(done)));
		for (Task task : List.of(listing, notListing, done)) {
			when(taskService.findById(task.getId())).thenReturn(Optional.of(task));
		}
		when(taskService.isTaskDone(listing)).thenReturn(false);
		when(taskService.isTaskDone(notListing)).thenReturn(false);
		when(taskService.isTaskDone(done)).thenReturn(true);
		Tag nis2Tag = Tag.builder().id(1L).value("NIS 2-tilsyn").build();
		when(tagService.findByValue("NIS 2-tilsyn")).thenReturn(Optional.of(nis2Tag));

		// When
		dbsService.tagOpenTasksListing(oversight);

		// Then
		assertThat(listing.getTags()).containsExactly(nis2Tag);
		assertThat(notListing.getTags()).isEmpty();
		assertThat(done.getTags()).isEmpty();
	}

	private static Task dbsTask(long id, String description) {
		Task task = new Task();
		task.setId(id);
		task.setName("Leverandør - System " + DBS_TASK_NAME_MARKER);
		task.setTaskType(TaskType.TASK);
		task.setDescription(description);
		return task;
	}

	private static Relation taskRelation(Task task) {
		return Relation.builder()
				.relationAId(300L)
				.relationAType(RelationType.DBSASSET)
				.relationBId(task.getId())
				.relationBType(RelationType.TASK)
				.build();
	}
}
