package dk.digitalidentity.bootstrap;

import dk.digitalidentity.Constants;
import dk.digitalidentity.config.OS2complianceConfiguration;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.StandardTemplateSectionDao;
import dk.digitalidentity.dao.TagDao;
import dk.digitalidentity.event.RiskCalculationChangedEvent;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.StandardTemplateSection;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.enums.NotificationSetting;
import dk.digitalidentity.model.entity.enums.RegisterSetting;
import dk.digitalidentity.model.entity.enums.ReportSetting;
import dk.digitalidentity.service.AssetOversightService;
import dk.digitalidentity.service.InactiveAssetTaskService;
import dk.digitalidentity.service.CatalogService;
import dk.digitalidentity.service.ChoiceListImporter;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.DPIAService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.ThreatAssessmentService;
import dk.digitalidentity.service.importer.DPIATemplateSectionImporter;
import dk.digitalidentity.service.importer.RegisterImporter;
import dk.digitalidentity.service.importer.StandardTemplateImporter;
import dk.digitalidentity.service.kle.KLEService;
import dk.digitalidentity.statistic.StatisticService;
import dk.digitalidentity.statistic.enumerable.AggregationMethod;
import dk.digitalidentity.statistic.enumerable.ChartType;
import dk.digitalidentity.statistic.enumerable.DateTimePreset;
import dk.digitalidentity.statistic.enumerable.Period;
import dk.digitalidentity.statistic.enumerable.SelectableAxis;
import dk.digitalidentity.statistic.enumerable.SelectablePeriod;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfiguration;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationListener;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dk.digitalidentity.Constants.DATA_MIGRATION_VERSION_SETTING;

/**
 * This class handles data bootstrapping/seeding.
 * Since OS2compliance comes with a lot of data baked in, we need some way of updating it when we make a new release,
 * this class does that by keeping track of what data version is the current one and then updating the data incrementally.
 * Much like flyway but for the actual database content and not structure.
 *
 * NOTE this file has grown in size, and is probably ripe for splitting up into smaller classes (maybe using flyway java migrations).
 */
@Slf4j
@Order(100)
@Component
@RequiredArgsConstructor
public class DataBootstrap implements ApplicationListener<ApplicationReadyEvent> {
	private final ChoiceListImporter choiceImporter;
	private final StandardTemplateImporter templateImporter;
	private final TagDao tagDao;
	private final RegisterImporter registerImporter;
	private final OS2complianceConfiguration config;
	private final SettingsService settingsService;
	private final StandardTemplateSectionDao standardTemplateSectionDao;
	private final CatalogService catalogService;
	private final ChoiceValueDao valueDao;
	private final PlatformTransactionManager transactionManager;
	private final DPIATemplateSectionImporter dpiaTemplateSectionImporter;
	private final DPIAService dpiaService;
	private final ChoiceService choiceService;
	private final RegisterService registerService;
	private final KLEService kleService;
	private final ChartConfigurationService chartConfigurationService;
	private final StatisticService statisticService;
	private final ThreatAssessmentService threatAssessmentService;
	private final ApplicationEventPublisher eventPublisher;
	private final TaskService taskService;
	private final AssetOversightService assetOversightService;
	private final InactiveAssetTaskService inactiveAssetTaskService;

	@Value("classpath:data/registers/*.json")
	private Resource[] registers;

	@Override
	public void onApplicationEvent(final ApplicationReadyEvent event) {
		if (!config.isSeedData()) {
			return;
		}
		incrementAndPerformIfVersion(0, this::seedV0);
		incrementAndPerformIfVersion(1, this::seedV1);
		incrementAndPerformIfVersion(2, this::seedV2);
		incrementAndPerformIfVersion(3, this::seedV3);
		incrementAndPerformIfVersion(4, this::seedV4);
		incrementAndPerformIfVersion(5, this::seedV5);
		incrementAndPerformIfVersion(6, this::seedV6);
		incrementAndPerformIfVersion(7, this::seedV7);
		incrementAndPerformIfVersion(8, this::seedV8);
		incrementAndPerformIfVersion(9, this::seedV9);
		incrementAndPerformIfVersion(10, this::seedV10);
		incrementAndPerformIfVersion(11, this::seedV11);
		incrementAndPerformIfVersion(12, this::seedV12);
		incrementAndPerformIfVersion(13, this::seedV13);
		incrementAndPerformIfVersion(14, this::seedV14);
		incrementAndPerformIfVersion(15, this::seedV15);
		incrementAndPerformIfVersion(16, this::seedV16);
		incrementAndPerformIfVersion(17, this::seedV17);
		incrementAndPerformIfVersion(18, this::seedV18);
		incrementAndPerformIfVersion(19, this::seedV19);
		incrementAndPerformIfVersion(20, this::seedV20);
		incrementAndPerformIfVersion(21, this::seedV21);
		incrementAndPerformIfVersion(22, this::seedV22);
		incrementAndPerformIfVersion(23, this::seedV23);
		incrementAndPerformIfVersion(24, this::seedV24);
		incrementAndPerformIfVersion(25, this::seedV25);
		incrementAndPerformIfVersion(26, this::seedV26);
		incrementAndPerformIfVersion(27, this::seedV27);
		incrementAndPerformIfVersion(28, this::seedV28);
		incrementAndPerformIfVersion(29, this::seedV29);
		incrementAndPerformIfVersion(30, this::seedV30);
		incrementAndPerformIfVersion(31, this::seedV31);
		incrementAndPerformIfVersion(32, this::seedV32);
		incrementAndPerformIfVersion(33, this::seedV33);
		incrementAndPerformIfVersion(34, this::seedV34);
		incrementAndPerformIfVersion(35, this::seedV35);
		incrementAndPerformIfVersion(36, this::seedV36);
		incrementAndPerformIfVersion(37, this::seedV37);
		incrementAndPerformIfVersion(38, this::seedV38);
		incrementAndPerformIfVersion(39, this::seedV39);
		incrementAndPerformIfVersion(40, this::seedV40);
		incrementAndPerformIfVersion(41, this::seedV41);
		incrementAndPerformIfVersion(42, this::seedV42);
		incrementAndPerformIfVersion(43, this::seedV43);
		incrementAndPerformIfVersion(44, this::seedV44);
		incrementAndPerformIfVersion(45, this::seedV45);
		incrementAndPerformIfVersion(46, this::seedV46);
		incrementAndPerformIfVersion(47, this::seedV47);
		incrementAndPerformIfVersion(48, this::seedV48);
		incrementAndPerformIfVersion(49, this::seedV49);
		incrementAndPerformIfVersion(50, this::seedV50);
		incrementAndPerformIfVersion(51, this::seedV51);
		incrementAndPerformIfVersion(52, this::seedV52);
	}

	/**
	 * Bevidst tom. Version 1.8 af KL's ark følger med releasen i {@code data/registers/}, så nye
	 * tilslutninger får den via {@link #addRegistersV0()} - men den bliver ikke rullet ud på
	 * eksisterende installationer.
	 * <p>
	 * Den oprindelige udgave kaldte {@code importRegister} + {@code updateRegisterGdprChoices} +
	 * {@code enrichWithKLE} for hver pakke, og gav hos den første installation der fik den
	 * (11-08-2026) 33 dubletter, oven i at de to andre kald overskrev kommunens egne rettelser af
	 * hjemmel og KLE på 20 og 29 fortegnelser.
	 * <p>
	 * <b>Årsagen er ikke v1.8.</b> 32 af de 33 dubletter har byte-identisk titel i v1.7 og v1.8, og
	 * de eneste titelforskelle mellem de to udgaver er afsluttende blanktegn, som kollationen
	 * {@code utf8mb4_danish_ci} (PAD SPACE) ignorerer. {@code importRegister} slår op med
	 * {@code findByNameAndDeletedFalse}, og det opslag fejler af to grunde, som begge er ældre end
	 * v1.8:
	 * <ul>
	 * <li><b>Titlen er ikke en stabil nøgle.</b> 23 af dubletterne havde ingen titel at ramme:
	 * kommunens fortegnelser hedder noget andet end de pakker vi shipper i dag ({@code 10a.},
	 * {@code 11b.}, dobbelte mellemrum, {@code \r\n} midt i titlen). Titlerne er drevet fra hinanden
	 * over flere kvartalsopdateringer, og 22 af v1.7's 94 titler ramte allerede ved siden af samme
	 * sted. Ingen v1.7→v1.8-mapping retter det - det, der skal bruges, er en identitet pr. aktivitet,
	 * og den findes ikke: {@code packageName} står på {@code kl_article30} for dem alle.</li>
	 * <li><b>Slettede fortegnelser er usynlige for opslaget.</b> De resterende 10 dubletter havde
	 * eksakt titelmatch, men kommunen havde soft-deleted dem. {@code deleted}-filteret skjuler dem,
	 * så seed'et genoprettede fortegnelser kommunen bevidst havde fjernet.</li>
	 * </ul>
	 * Et {@code seedVxx}, der kalder {@code importRegister} på en installation i drift, opretter
	 * derfor dubletter, indtil begge dele er løst. Se {@code scripts/README.md}.
	 * <p>
	 * Slottet står tilbage som no-op med vilje: den ramte installation nåede at få
	 * {@code seed_version} sat til 47, og fjernes kaldet i {@link #onApplicationEvent}, ville den
	 * springe det næste seed over, fordi versionerne kun matcher eksakt.
	 */
	private void seedV46() {
		// Med vilje tom - se javadoc.
	}

	private void seedV52() {
		inactiveAssetTaskService.tagOpenTasksOnInactiveAssets();
	}

	private void seedV51() {
		try {
			choiceImporter.importValues("./data/choices/register-values.json");
			choiceImporter.importList("./data/choices/register-gdpr.json");
		}
		catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void seedV50() {
		try {
			choiceImporter.importValues("./data/choices/ai-requirement-values.json");
			choiceImporter.importList("./data/choices/ai-requirement-list.json");
			choiceImporter.importValues("./data/choices/ai-personal-data-values.json");
			choiceImporter.importList("./data/choices/ai-personal-data-list.json");
		}
		catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	/** Sand som udgangspunkt, så ingen installation mister den fulde beskrivelse den har i dag. */
	private void seedV49() {
		settingsService.createSetting(Constants.RISK_ASSESSMENT_SHOW_FULL_MEASURE_DESCRIPTION, "true", "risk", true);
	}

	/**
	 * "Hændelser (Cirkeldiagram)" fik ved en fejl {@code groupTimeByField(Period.MONTH)} kopieret med
	 * fra søjlediagram-konfigurationen. Feltet overskrev cirkeldiagrammets valglistebaserede fordeling
	 * med en månedsgruppering, uanset hvilket felt brugeren valgte - se {@code generatePieChart}.
	 */
	private void seedV48() {
		chartConfigurationService.findByName("Hændelser (Cirkeldiagram)").ifPresent(chart -> {
			chart.setGroupTimeByField(null);
			chartConfigurationService.saveAll(List.of(chart));
		});
	}

	private void seedV47() {
		settingsService.createSetting(Constants.ASSET_SYNC_NOTIFICATION_RECIPIENT_EMAIL, "", "assetsync", true);
		settingsService.createSetting(Constants.ASSET_SYNC_NOTIFY_ON_CREATED, "false", "assetsync", true);
		settingsService.createSetting(Constants.ASSET_SYNC_NOTIFY_ON_DEACTIVATED, "false", "assetsync", true);
	}

	private void seedV45() {
		// Same repair as seedV44, re-run because repairMisbookedDbsOversightLogs has since been widened
		// to also move a log off an older DBS tilsyn task — not just off the generic CHECK task. That is
		// the far more common case: the old selector consistently picked the oldest tilsyn task, so a
		// tilsyn registered after a newer task had been imported was booked onto the older one and left
		// the newer one standing overdue. Environments that already ran seedV44 would otherwise never
		// get the widened pass. The repair is idempotent, so running it again is harmless.
		repairMisbookedOversightLogs("seedV45");
	}

	private void seedV44() {
		// seedV41 booked oversight completions via the then-buggy task selection, so a "Tilsyn udført"
		// log could land on an older tilsyn task on the same asset while the real "DBS tilsyn" task
		// stayed overdue. Move such misbooked logs onto the correct, still-open DBS tilsyn task.
		repairMisbookedOversightLogs("seedV44");
	}

	private void repairMisbookedOversightLogs(final String seedName) {
		final List<Asset> dbsAssets = taskService.findAllTasks().stream()
				.map(taskService::findOversightAsset)
				.flatMap(Optional::stream)
				.filter(Asset.class::isInstance)
				.map(Asset.class::cast)
				.filter(a -> a.getSupervisoryModel() != null
						&& a.getSupervisoryModel().getIdentifier() != null
						&& a.getSupervisoryModel().getIdentifier().startsWith(Constants.DBS_SUPERVISION_MODEL_IDENTIFIER_PREFIX))
				.distinct()
				.toList();
		int moved = 0;
		for (final Asset asset : dbsAssets) {
			moved += assetOversightService.repairMisbookedDbsOversightLogs(asset);
		}
		log.info("{}: moved {} misbooked oversight log(s) onto the correct DBS task across {} DBS asset(s)",
				seedName, moved, dbsAssets.size());
	}

	private void seedV43() {
		settingsService.createSetting(Constants.DBS_OVERSIGHT_RECIPIENT_SETTING, "", "dbs", true);
	}

	void incrementAndPerformIfVersion(final int version, final Runnable applier) {
		final TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
		transactionTemplate.execute(status -> {
			final int currentVersion = settingsService.getIntForUpdate(DATA_MIGRATION_VERSION_SETTING, 0);
			if (currentVersion == version) {
				applier.run();
				settingsService.setInt(DATA_MIGRATION_VERSION_SETTING, version + 1);
			}
			return 0;
		});
	}

	private void seedV42() {
		List<ChartConfiguration> toSave = new ArrayList<>();

		ChartConfiguration taskDashboardChart = chartConfigurationService.findByName("Fordeling af opgaver").orElse(null);
		if (taskDashboardChart != null) {
			taskDashboardChart.setSelectablePeriod(SelectablePeriod.NONE);
			toSave.add(taskDashboardChart);
		}
		ChartConfiguration incidentStackedBarChart = chartConfigurationService.findByName("Hændelser (Søjlediagram)").orElse(null);
		if (incidentStackedBarChart != null) {
			incidentStackedBarChart.setSelectablePeriod(SelectablePeriod.NONE);
			toSave.add(incidentStackedBarChart);
		}

		chartConfigurationService.saveAll(toSave);
	}

	private void seedV41() {
		// Find open tasks where dead-line is passed, for each task check if they are associated with an oversight that has been performed
		// and in that case finish the task.
		taskService.findAllTasks()
				.forEach(t -> {
					taskService.findOversightAsset(t).stream()
							.filter(a -> a instanceof Asset)
							.map(a -> (Asset) a)
							.filter(a -> a.getAssetOversights() != null
									&& a.getSupervisoryModel() != null
									&& "supervision-model-dbs-123456".equals(a.getSupervisoryModel().getIdentifier()))
							.forEach(a -> a.getAssetOversights()
									.forEach(assetOversightService::createTaskLogForAssociatedTask));
				});
	}

	private void seedV40() {
		settingsService.setString(Constants.RISK_MATRIX_USE_RESIDUAL, "false");
		settingsService.setString(Constants.RISK_ASSESSMENT_USE_RESIDUAL, "false");
		settingsService.flush();
		eventPublisher.publishEvent(new RiskCalculationChangedEvent());
	}

	private void seedV39() {
		settingsService.createSetting(Constants.RISK_ASSESSMENT_USE_RESIDUAL, "true", "risk", true);
		settingsService.createSetting(Constants.RISK_MATRIX_USE_RESIDUAL, "true", "risk", true);
	}

	private void seedV35() {
		settingsService.createSetting(KitosConstants.KITOS_ENABLE_SYNC_ITSYSTEMS, "true", "kitos", true);
	}

	private void seedV38() {
		Optional<ChartConfiguration> overdueTaskConfig = chartConfigurationService.findByName("Overskredne opgaver");
		if (overdueTaskConfig.isPresent()) {
			List<String> allowedXFields = overdueTaskConfig.get().getAllowedXFieldChoices();
			allowedXFields.clear();
			allowedXFields.addAll(Arrays.asList("responsibleUsers.name", "responsibleOu"));
			chartConfigurationService.saveAll(List.of(overdueTaskConfig.get()));
		}
	}

	private void seedV37() {
		ChoiceList choiceList = ChoiceList.builder()
				.identifier("task-description-template")
				.name("Opgavebeskrivelses skabelon")
				.multiSelect(false)
				.customizable(true)
				.build();

		choiceService.save(choiceList);
	}

	private void seedV34() {
		threatAssessmentService.findAll().forEach(threatAssessmentService::setThreatAssessmentColor);
	}

	private void seedV36() {
		settingsService.createSetting(Constants.ALLOW_MULTIPLE_RESPONSIBLE_ON_TASKS, String.valueOf(true), "general", true);
	}

	private void seedV33() {
		choiceService.findChoiceList("dp-person-categories-sensitive-list").ifPresent(list -> list.setCustomizable(true));
	}

	private void seedV32() {
		// Repeat 29... we was missing subjects
		seedV29();
	}

	private void seedV31() {
		chartConfigurationService.saveAll(
				buildChartConfigurations()
		);
	}

	@SneakyThrows
	private void seedV30() {
		// Make sure we have all kitos settings available
		settingsService.createSetting(KitosConstants.KITOS_OWNER_ROLE_SETTING_KEY, "", "kitos", true);
		settingsService.createSetting(KitosConstants.KITOS_RESPONSIBLE_ROLE_SETTING_KEY, "", "kitos", true);
		settingsService.createSetting(KitosConstants.KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_KEY, "", "kitos", true);
		settingsService.createSetting(KitosConstants.KITOS_FIELDS_CONTRACT_END, "", "kitos", true);
		settingsService.createSetting(KitosConstants.KITOS_FIELDS_CONTRACT_DATE, "", "kitos", true);
		settingsService.createSetting(KitosConstants.KITOS_FIELDS_ASSET_LINK_SOURCE, "", "kitos", true);
	}

	// TODO 2025/08/18 Remove when all is migrated
	@SneakyThrows
	private void seedV29() {
		final List<Resource> sortedResources = new ArrayList<>(Arrays.asList(registers));
		sortedResources.sort(Comparator.comparing(Resource::getFilename));
		for (final Resource register : sortedResources) {
			registerImporter.enrichWithKLE(register);
		}
	}

	// TODO 2025/08/18 Remove when all is migrated
	@SneakyThrows
	private void seedV28() {
		registerService.findByName("03. Behandling af personoplysninger i forbindelse med dagpenge, efterløn/feriedagpenge og seniorjob")
				.ifPresent(r -> r.setName("03. Behandling af personoplysninger i forbindelse med dagpenge, efterløn/feriedagpenge, seniorjob og sygedagpengeforsikring"));
		registerService.findByName("58. Behandling af personoplysninger i forbindelse med personlig hjælp herunder anvendelse af velfærdsteknologiske hjælpemidler, frit valg til personlig hjælp samt delegation")
				.ifPresent(r -> r.setName("58. Behandling af personoplysninger i forbindelse med personlig hjælp herunder anvendelse af velfærdsteknologiske hjælpemidler og frit valg til personlig hjælp."));
		registerService.findByName("61. Behandling af personoplysninger i forbindelse med hjemmesygepleje, genoptræning og behandlingstilbud efter serviceloven")
				.ifPresent(r -> r.setName("61. Behandling af personoplysninger i forbindelse med hjemmesygepleje, genoptræning og behandlingstilbud efter sundhedsloven"));
	}

	/**
	 * Load initial KLE data, and add it to registers
	 */
	private void seedV27() {
		kleService.loadFromClassPath();
	}

	private void seedV26() {
		for (ReportSetting setting : ReportSetting.values()) {
			settingsService.createSetting(setting.getKey(), "", "report", true);
		}
	}

	private void seedV25() {
		// Update each of these specific lists to be editable
		Set<String> listIdentifiers = Set.of("dp-access-who-list", "dp-access-count-list", "dp-count-processing-list", "dp-categories-list", "dp-person-categories-list", "dp-person-storage-duration-list", "dp-receiver-list");
		for (String identifier : listIdentifiers) {
			Optional<ChoiceList> list = choiceService.findChoiceList(identifier);
			if (list.isEmpty()) {
				continue;
			}

			list.get().setCustomizable(true);
		}
		settingsService.createSetting(KitosConstants.KITOS_OWNER_ROLE_SETTING_INPUT_FIELD_NAME, "Systemejer", "asset", true);
		settingsService.createSetting(KitosConstants.KITOS_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME, "Systemansvarlig", "asset", true);
		settingsService.createSetting(KitosConstants.KITOS_OPERATION_RESPONSIBLE_ROLE_SETTING_INPUT_FIELD_NAME, "Driftsansvarlig", "asset", true);
	}

	private void seedV24() {
		ChoiceList choiceList = choiceService.saveChoiceList(ChoiceList.builder()
				.identifier("record-of-processing-activity-regarding")
				.name("Fortegnelse over behandlingsaktivitet angående")
				.multiSelect(true)
				.customizable(true)
				.values(new ArrayList<>())
				.build());

		// Migrate data from existing column to choicelists
		final Map<String, ChoiceValue> choices = new HashMap<>();
		registerService.findAll().stream()
				.filter(r -> r.getOldRegisterRegarding() != null && !r.getOldRegisterRegarding().isEmpty())
				.forEach(r -> {
					final String oldValue = r.getOldRegisterRegarding();
					// Avoid duplicates
					if (choices.containsKey(oldValue)) {
						if (choiceList.getValues().stream()
								.noneMatch(v -> v.getIdentifier().equals(choices.get(oldValue).getIdentifier()))) {
							choiceList.getValues().add(choices.get(oldValue));
						}
					}
					else {
						final ChoiceValue oldValueChoice = ChoiceValue.builder()
								.caption(oldValue)
								.description(oldValue)
								.identifier(UUID.randomUUID().toString())
								.build();
						choiceList.getValues().add(oldValueChoice);
						choices.put(oldValue, oldValueChoice);
					}
					r.setRegisterRegarding(Set.of(choices.get(oldValue)));
				});
	}

	private void seedV23() {
		settingsService.createSetting(RegisterSetting.CUSTOMRESPONSIBLEUSERFIELDNAME.getValue(), "Ansvarlig for udfyldelse", "register", true);
	}

	private void seedV22() {
		dpiaService.findAll()
				.forEach(dpia -> {
					if (dpia.getDpiaScreening() != null) {
						dpia.getDpiaScreening().setConclusion(dpiaService.calculateScreeningConclusion(dpia.getDpiaScreening().getDpiaScreeningAnswers()));
						dpiaService.save(dpia);
					}
				});
	}

	private void seedV21() {
		settingsService.createSetting(NotificationSetting.SEVENDAYSBEFORE.getValue(), "true", "notification", true);
		settingsService.createSetting(NotificationSetting.ONEDAYBEFORE.getValue(), "false", "notification", true);
		settingsService.createSetting(NotificationSetting.ONDAY.getValue(), "false", "notification", true);
		settingsService.createSetting(NotificationSetting.EVERYSEVENDAYSAFTER.getValue(), "false", "notification", true);
	}

	private void seedV20() {

	}

	private void seedV19() {
		try {
			dpiaTemplateSectionImporter.importDPIATemplateSections("./data/dpia/dpia_template_sections.json");
			choiceImporter.importValues("./data/choices/dpia-quality-values.json");
			choiceImporter.importList("./data/choices/dpia-quality-list.json");
		}
		catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void seedV18() {
		settingsService.createSetting("inactiveResponsibleEmail", "", "general", true);
	}

	private void seedV15() {
		valueDao.findByIdentifier("register-gdpr-p6-f")
				.ifPresent(c -> c.setDescription("Behandling er nødvendig for, at den dataansvarlige eller en tredjemand kan forfølge en legitim interesse, medmindre den registreredes interesser eller grundlæggende rettigheder og frihedsrettigheder, der kræver beskyttelse af personoplysninger, går forud herfor, navnlig hvis den registrerede er et barn. <b>Første afsnit, litra f), gælder ikke for behandling, som offentlige myndigheder foretager som led i udførelsen af deres opgaver.</b>"));
	}

	private void seedV16() {
		// No longer needed
	}

	private void seedV17() {
		// No longer needed
	}

	private void seedV14() {
		// No longer needed
	}

	private void seedV13() {
		// No longer needed
	}

	private void seedV12() {
		// No longer needed
	}

	private void seedV11() {
		// No longer needed
	}

	/*
	 * Add sort key by extracting digits from the threats identifier.
	 */
	private void seedV10() {
		final List<ThreatCatalog> catalogList = catalogService.findAll();
		for (final ThreatCatalog catalog : catalogList) {
			catalog.getThreats()
					.forEach(threat -> {
						final String identifierDigits = StringUtils.getDigits(threat.getIdentifier());
						if (identifierDigits != null && !identifierDigits.isEmpty()) {
							threat.setSortKey(Long.parseLong(identifierDigits));
						}
					});
		}
	}

	private void seedV9() {
		// No longer needed
	}

	private void seedV8() {
		// No longer needed
	}

	private void seedV7() {
		// All non iso 27002 should be selected by default
		standardTemplateSectionDao.findByIdentifierStartsWith("nsis").stream()
				.map(StandardTemplateSection::getStandardSection)
				.filter(Objects::nonNull)
				.forEach(s -> s.setSelected(true));
	}

	private void seedV6() {
		// No longer needed
	}

	private void seedV5() {
		// No longer needed
	}

	private void seedV4() {
		// No longer needed
	}

	private void seedV3() {
		// No longer needed
	}

	private void seedV2() {
		// No longer needed
	}

	private void seedV1() {
		// NSIS 4.1.4 was missing in the initial release
		try {
			templateImporter.importStandardSections("./data/standards/nsis2_missing_section.json");
			// And 5+ from 4.1.3 should actually have been in 4.1.4
			final StandardTemplateSection newParent = standardTemplateSectionDao.findById("nsis_2_0_2a_414").orElseThrow();
			standardTemplateSectionDao.findById("nsis_2_0_2a_413_5").ifPresent(s -> {
				s.setSection("1");
				s.setSortKey(1);
				s.setParent(newParent);
				newParent.getChildren().add(s);
			});
			standardTemplateSectionDao.findById("nsis_2_0_2a_413_6").ifPresent(s -> {
				s.setSection("2");
				s.setSortKey(2);
				s.setParent(newParent);
				newParent.getChildren().add(s);
			});
			standardTemplateSectionDao.findById("nsis_2_0_2a_413_7").ifPresent(s -> {
				s.setSection("3");
				s.setSortKey(3);
				s.setParent(newParent);
				newParent.getChildren().add(s);
			});
			standardTemplateSectionDao.findById("nsis_2_0_2a_413_Q").ifPresent(s -> {
				s.setSection("4");
				s.setSortKey(4);
				s.setParent(newParent);
				newParent.getChildren().add(s);
			});
			standardTemplateSectionDao.findById("nsis_2_0_2a_413_QQ").ifPresent(s -> {
				s.setSection("5");
				s.setSortKey(5);
				s.setParent(newParent);
				newParent.getChildren().add(s);
			});
		}
		catch (final IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void seedV0() {
		try {
			choiceImporter.importValues("./data/choices/measures-values.json");
			choiceImporter.importMeasuresList("./data/choices/measures-list.json");

			choiceImporter.importValues("./data/choices/dpia-values.json");
			choiceImporter.importDPIAList("./data/choices/dpia-questions.json");

			choiceImporter.importValues("./data/choices/register-values.json");
			choiceImporter.importList("./data/choices/register-gdpr.json");
			choiceImporter.importList("./data/choices/register-gdpr-p6.json");
			choiceImporter.importList("./data/choices/register-gdpr-p7.json");

			choiceImporter.importValues("./data/choices/data-processing-values.json");
			choiceImporter.importList("./data/choices/data-processing-access-count-list.json");
			choiceImporter.importList("./data/choices/data-processing-access-who-list.json");
			choiceImporter.importList("./data/choices/data-processing-categories-list.json");
			choiceImporter.importList("./data/choices/data-processing-person-categories-list.json");
			choiceImporter.importList("./data/choices/data-processing-person-categories-sensitive-list.json");
			choiceImporter.importList("./data/choices/data-processing-person-count-list.json");
			choiceImporter.importList("./data/choices/data-processing-person-storage-duration-list.json");
			choiceImporter.importList("./data/choices/data-processing-receiver-list.json");
			choiceImporter.importList("./data/choices/data-processing-supplier-accept-list.json");

			templateImporter.importStandardTemplate("./data/standards/iso27001.json");
			templateImporter.importStandardSections("./data/standards/iso27001_sections.json");
			templateImporter.importStandardTemplate("./data/standards/iso27002.json");
			templateImporter.importStandardSections("./data/standards/iso27002_sections.json");
			templateImporter.importStandardTemplate("./data/standards/iso27002_2017.json");
			templateImporter.importStandardSections("./data/standards/iso27002_2017_sections.json");
			templateImporter.importStandardTemplate("./data/standards/nsis2.json");
			templateImporter.importStandardSections("./data/standards/nsis2_sections.json");

			addRegistersV0();
			addTagsV0();
		}
		catch (final IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void addRegistersV0() throws IOException {
		final List<Resource> sortedResources = new ArrayList<>(Arrays.asList(registers));
		sortedResources.sort(Comparator.comparing(Resource::getFilename));
		for (final Resource register : sortedResources) {
			registerImporter.importRegister(register);
		}
	}

	private void addTagsV0() {
		if (tagDao.findByValue("NSIS").isEmpty()) {
			final Tag nsis = new Tag();
			nsis.setValue("NSIS");
			tagDao.save(nsis);
		}

		if (tagDao.findByValue("RA-revision").isEmpty()) {
			final Tag ra = new Tag();
			ra.setValue("RA-revision");
			tagDao.save(ra);
		}

		if (tagDao.findByValue("IT-revision").isEmpty()) {
			final Tag it = new Tag();
			it.setValue("IT-revision");
			tagDao.save(it);
		}

		if (tagDao.findByValue("NIS2").isEmpty()) {
			final Tag nis2 = new Tag();
			nis2.setValue("NIS2");
			tagDao.save(nis2);
		}
	}

	private List<ChartConfiguration> buildChartConfigurations() {
		return List.of(
				ChartConfiguration.builder()
						.entityName("Task")
						.section("Dashboard")
						.name("Fordeling af opgaver")
						.type(ChartType.STACKEDBAR)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(true)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("nextDeadline"))
						.allowedYFieldChoices(List.of("taskType"))
						.selectablePeriod(SelectablePeriod.BOTH)
						.selectableDateField(false)
						.allowedDateFieldChoices(List.of("nextDeadline"))
						.groupTimeByField(Period.MONTH)
						.defaultStartTime(DateTimePreset.YEAR_START)
						.defaultEndTime(DateTimePreset.YEAR_END)
						.build(),
				ChartConfiguration.builder()
						.entityName("Task")
						.section("Task")
						.name("Øjebliksbillede af opgaver")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("status"))
						.allowedYFieldChoices(new ArrayList<>())
						.selectablePeriod(SelectablePeriod.NONE)
						.selectableDateField(false)
						.allowedDateFieldChoices(new ArrayList<>())
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.NONE)
						.defaultEndTime(DateTimePreset.NONE)
						.build(),
				ChartConfiguration.builder()
						.entityName("Task")
						.section("Task")
						.name("Overskredne opgaver")
						.type(ChartType.BAR)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.X_ONLY)
						.allowedXFieldChoices(List.of("responsibleUsers.name", "responsibleOu"))
						.allowedYFieldChoices(new ArrayList<>())
						.selectablePeriod(SelectablePeriod.NONE)
						.selectableDateField(false)
						.allowedDateFieldChoices(List.of("nextDeadline"))
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.NONE)
						.defaultEndTime(DateTimePreset.CURRENT_TIME)
						.build(),
				ChartConfiguration.builder()
						.entityName("Incident")
						.section("Incident")
						.name("Hændelser (Søjlediagram)")
						.type(ChartType.STACKEDBAR)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.Y_ONLY)
						.allowedXFieldChoices(List.of(statisticService.getPrefixForField(Incident.class) + "createdAt"))
						.allowedYFieldChoices(new ArrayList<>()) // This chart is special, with allowed choices generated from obligatory incident fields at runtime
						.selectablePeriod(SelectablePeriod.BOTH)
						.selectableDateField(false)
						.allowedDateFieldChoices(List.of("createdAt"))
						.groupTimeByField(Period.MONTH)
						.defaultStartTime(DateTimePreset.YEAR_START)
						.defaultEndTime(DateTimePreset.YEAR_END)
						.build(),
				ChartConfiguration.builder()
						.entityName("Incident")
						.section("Incident")
						.name("Hændelser (Cirkeldiagram)")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.Y_ONLY)
						.allowedXFieldChoices(List.of(statisticService.getPrefixForField(Incident.class) + "createdAt"))
						.allowedYFieldChoices(new ArrayList<>()) // This chart is special, with allowed choices generated from obligatory incident fields at runtime
						.selectablePeriod(SelectablePeriod.NONE)
						.selectableDateField(false)
						.allowedDateFieldChoices(List.of("createdAt"))
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.YEAR_START)
						.defaultEndTime(DateTimePreset.YEAR_END)
						.build(),
				ChartConfiguration.builder()
						.entityName("Asset")
						.section("DPIA")
						.name("Fordeling af konsekvensanalyser")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("dpiaCompletionStatus"))
						.allowedYFieldChoices(List.of("dpiaCompletionStatus"))
						.selectablePeriod(SelectablePeriod.NONE)
						.selectableDateField(false)
						.allowedDateFieldChoices(new ArrayList<>())
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.NONE)
						.defaultEndTime(DateTimePreset.NONE)
						.build(),
				ChartConfiguration.builder()
						.entityName("DPIA")
						.section("DPIA")
						.name("Screening af konsekvensanalyser")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("dpiaScreening.conclusion"))
						.allowedYFieldChoices(List.of("dpiaScreening.conclusion"))
						.selectablePeriod(SelectablePeriod.NONE)
						.selectableDateField(false)
						.allowedDateFieldChoices(new ArrayList<>())
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.NONE)
						.defaultEndTime(DateTimePreset.NONE)
						.build(),
				ChartConfiguration.builder()
						.entityName("ThreatAssessment")
						.section("ThreatAssessment")
						.name("Fordeling af risikovurderinger")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("assessment"))
						.allowedYFieldChoices(List.of("assessment"))
						.selectablePeriod(SelectablePeriod.BOTH)
						.selectableDateField(true)
						.allowedDateFieldChoices(List.of("updatedAt"))
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.MONTH_START)
						.defaultEndTime(DateTimePreset.MONTH_END)
						.build(),
				ChartConfiguration.builder()
						.entityName("Asset")
						.section("ThreatAssessment")
						.name("Status på udførelse")
						.type(ChartType.PIE)
						.aggregation(AggregationMethod.COUNT)
						.ownerOnly(false)
						.selectableAxis(SelectableAxis.NONE)
						.allowedXFieldChoices(List.of("threatAssessmentCompletionStatus"))
						.allowedYFieldChoices(List.of("threatAssessmentCompletionStatus"))
						.selectablePeriod(SelectablePeriod.BOTH)
						.selectableDateField(false)
						.allowedDateFieldChoices(List.of("updatedAt"))
						.groupTimeByField(null)
						.defaultStartTime(DateTimePreset.MONTH_START)
						.defaultEndTime(DateTimePreset.MONTH_END)
						.build()
		);
	}
}
