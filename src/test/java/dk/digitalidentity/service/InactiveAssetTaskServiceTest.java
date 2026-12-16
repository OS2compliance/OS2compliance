package dk.digitalidentity.service;

import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static dk.digitalidentity.service.InactiveAssetTaskService.INACTIVE_ASSET_TAG_VALUE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InactiveAssetTaskServiceTest {
	@Mock
	private TaskService taskService;
	@Mock
	private RelationService relationService;
	@Mock
	private TagDao tagDao;
	@Mock
	private NotifyService notifyService;
	@Mock
	private AssetDao assetDao;

	private InactiveAssetTaskService service;
	private Tag inactiveTag;

	@BeforeEach
	void setUp() {
		service = new InactiveAssetTaskService(taskService, relationService, tagDao, notifyService, assetDao);
		inactiveTag = Tag.builder().id(99L).value(INACTIVE_ASSET_TAG_VALUE).build();
	}

	@Test
	void inactivationTagsOpenTasksAndNotifiesAboutThem() {
		final Asset asset = asset(1L, false);
		final Task open = task(10L);
		final Task done = task(11L);
		final Task deleted = task(12L);
		deleted.setDeleted(true);
		relatedTasks(asset, open, done, deleted);
		when(taskService.isTaskDone(any())).thenAnswer(invocation -> invocation.getArgument(0) == done);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.of(inactiveTag));

		service.onAssetInactivated(asset);

		assertThat(open.getTags()).containsExactly(inactiveTag);
		assertThat(done.getTags()).isEmpty();
		assertThat(deleted.getTags()).isEmpty();
		verify(notifyService).notifyResponsiblesAboutInactiveAsset(asset, List.of(open));
	}

	@Test
	void inactivationCreatesTheTagWhenItIsMissing() {
		final Asset asset = asset(1L, false);
		final Task open = task(10L);
		relatedTasks(asset, open);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.empty());
		when(tagDao.save(any(Tag.class))).thenReturn(inactiveTag);

		service.onAssetInactivated(asset);

		assertThat(open.getTags()).containsExactly(inactiveTag);
	}

	@Test
	void inactivationWithoutOpenTasksDoesNothing() {
		final Asset asset = asset(1L, false);
		relatedTasks(asset);

		service.onAssetInactivated(asset);

		verifyNoInteractions(tagDao, notifyService);
	}

	@Test
	void reactivationRemovesTheTag() {
		final Asset asset = asset(1L, true);
		final Task tagged = task(10L);
		tagged.getTags().add(inactiveTag);
		relatedTasks(asset, tagged);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.of(inactiveTag));
		when(relationService.findAllRelatedTo(tagged)).thenReturn(List.of(asset));

		service.onAssetReactivated(asset);

		assertThat(tagged.getTags()).isEmpty();
	}

	@Test
	void reactivationKeepsTheTagWhenAnotherRelatedAssetIsInactive() {
		final Asset asset = asset(1L, true);
		final Asset otherInactive = asset(2L, false);
		final Task tagged = task(10L);
		tagged.getTags().add(inactiveTag);
		relatedTasks(asset, tagged);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.of(inactiveTag));
		when(relationService.findAllRelatedTo(tagged)).thenReturn(List.of(asset, otherInactive));

		service.onAssetReactivated(asset);

		assertThat(tagged.getTags()).containsExactly(inactiveTag);
	}

	@Test
	void reactivationIgnoresADeletedInactiveAsset() {
		final Asset asset = asset(1L, true);
		final Asset deletedInactive = asset(2L, false);
		deletedInactive.setDeleted(true);
		final Task tagged = task(10L);
		tagged.getTags().add(inactiveTag);
		relatedTasks(asset, tagged);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.of(inactiveTag));
		when(relationService.findAllRelatedTo(tagged)).thenReturn(List.of(asset, deletedInactive));

		service.onAssetReactivated(asset);

		assertThat(tagged.getTags()).isEmpty();
	}

	@Test
	void reactivationWithoutTheTagInTheDatabaseDoesNothing() {
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.empty());

		service.onAssetReactivated(asset(1L, true));

		verifyNoInteractions(taskService, relationService);
	}

	@Test
	void backfillTagsWithoutSendingMail() {
		final Asset inactive = asset(1L, false);
		final Task open = task(10L);
		when(assetDao.findByActiveFalseAndDeletedFalse()).thenReturn(List.of(inactive));
		relatedTasks(inactive, open);
		when(tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)).thenReturn(Optional.of(inactiveTag));

		service.tagOpenTasksOnInactiveAssets();

		assertThat(open.getTags()).containsExactly(inactiveTag);
		verify(notifyService, never()).notifyResponsiblesAboutInactiveAsset(any(), anyList());
	}

	@SuppressWarnings("unchecked")
	private void relatedTasks(final Asset asset, final Task... tasks) {
		when(taskService.findRelatedTasks(eq(asset), any(Predicate.class))).thenAnswer(invocation -> {
			final Predicate<Task> predicate = invocation.getArgument(1);
			return List.of(tasks).stream().filter(predicate).toList();
		});
	}

	private static Asset asset(final long id, final boolean active) {
		final Asset asset = new Asset();
		asset.setId(id);
		asset.setActive(active);
		return asset;
	}

	private static Task task(final long id) {
		final Task task = new Task();
		task.setId(id);
		task.setName("Opgave " + id);
		return task;
	}
}
