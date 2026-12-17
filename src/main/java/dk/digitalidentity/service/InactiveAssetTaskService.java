package dk.digitalidentity.service;

import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InactiveAssetTaskService {
	public static final String INACTIVE_ASSET_TAG_VALUE = "Inaktivt aktiv";

	private final TaskService taskService;
	private final RelationService relationService;
	private final TagDao tagDao;
	private final NotifyService notifyService;
	private final AssetDao assetDao;

	@Transactional
	public void onAssetInactivated(final Asset asset) {
		final List<Task> openTasks = tagOpenTasks(asset);
		if (openTasks.isEmpty()) {
			return;
		}

		log.info("Asset id={} made inactive, tagged {} open tasks", asset.getId(), openTasks.size());
		try {
			notifyService.notifyResponsiblesAboutInactiveAsset(asset, openTasks);
		}
		catch (final RuntimeException e) {
			// A failing mail must not roll back the inactivation
			log.error("Could not notify responsibles about inactive asset id={}", asset.getId(), e);
		}
	}

	@Transactional
	public void onAssetReactivated(final Asset asset) {
		final Tag tag = tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE).orElse(null);
		if (tag == null) {
			return;
		}

		for (final Task task : taskService.findRelatedTasks(asset, t -> hasTag(t, tag))) {
			if (!isRelatedToOtherInactiveAsset(task, asset)) {
				task.getTags().removeIf(t -> t.getId() == tag.getId());
			}
		}
	}

	@Transactional
	public void tagOpenTasksOnInactiveAssets() {
		for (final Asset asset : assetDao.findByActiveFalseAndDeletedFalse()) {
			tagOpenTasks(asset);
		}
	}

	private List<Task> tagOpenTasks(final Asset asset) {
		final List<Task> openTasks = taskService.findRelatedTasks(asset, t -> !t.isDeleted() && !taskService.isTaskDone(t));
		if (openTasks.isEmpty()) {
			return openTasks;
		}

		final Tag tag = getOrCreateTag();
		for (final Task task : openTasks) {
			if (!hasTag(task, tag)) {
				task.getTags().add(tag);
			}
		}
		return openTasks;
	}

	private boolean isRelatedToOtherInactiveAsset(final Task task, final Asset reactivated) {
		return relationService.findAllRelatedTo(task).stream()
			.filter(Asset.class::isInstance)
			.map(Asset.class::cast)
			.filter(other -> !Objects.equals(other.getId(), reactivated.getId()))
			.anyMatch(other -> !other.isDeleted() && !other.isActive());
	}

	private Tag getOrCreateTag() {
		return tagDao.findByValue(INACTIVE_ASSET_TAG_VALUE)
			.orElseGet(() -> tagDao.save(Tag.builder().value(INACTIVE_ASSET_TAG_VALUE).build()));
	}

	private static boolean hasTag(final Task task, final Tag tag) {
		return task.getTags().stream().anyMatch(t -> t.getId() == tag.getId());
	}
}
