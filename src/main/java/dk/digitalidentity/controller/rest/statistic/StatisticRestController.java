package dk.digitalidentity.controller.rest.statistic;

import dk.digitalidentity.security.annotations.sections.RequireNoSection;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.DPIA;
import dk.digitalidentity.model.entity.Incident;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.security.annotations.crud.RequireReadAll;
import dk.digitalidentity.statistic.dto.chartJS.ChartJsConfigDTO;
import dk.digitalidentity.statistic.dto.chartJS.ChartJsDataDTO;
import dk.digitalidentity.statistic.enumerable.Period;
import dk.digitalidentity.statistic.interfaces.StatisticEnabled;
import dk.digitalidentity.statistic.StatisticService;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfiguration;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfigurationService;
import dk.digitalidentity.statistic.StatisticSectionAccess;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Slf4j
@RestController
@RequireNoSection
@RequestMapping("rest/statistic")
@RequiredArgsConstructor
public class StatisticRestController {
	private final StatisticService statisticService;
	private final ChartConfigurationService chartConfigurationService;

	private final Map<String, Class<? extends StatisticEnabled>> entityMap = Map.of
			(
					"asset".toLowerCase(), Asset.class,
					"incident".toLowerCase(), Incident.class,
					"task".toLowerCase(), Task.class,
					"dpia".toLowerCase(), DPIA.class,
					"threatAssessment".toLowerCase(), ThreatAssessment.class
			);

	@RequireReadAll
	@GetMapping("{chartId}")
	public ResponseEntity<ChartJsConfigDTO> getChart(
			@PathVariable Long chartId,
			@RequestParam(required = false) final String x, // X-axis field, usually for label
			@RequestParam(required = false) final String y, // Y-axis field, usually for values
			@RequestParam(required = false) final Period groupTimeBy,
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate startDate,
			@RequestParam(required = false) @DateTimeFormat(pattern = "dd/MM-yyyy") final LocalDate endDate,
			@RequestParam(required = false) final Long incidentFieldId
	) {
		// find the relevant chart config
		ChartConfiguration chartConfig = chartConfigurationService.findById(chartId)
				.orElseThrow();

		// the chart exposes data for the entity type, so the user must have that module
		StatisticSectionAccess.ensureSectionFor(chartConfig.getEntityName());

		// find the relevant class
		Class<? extends StatisticEnabled> entityClass = entityMap.get(chartConfig.getEntityName().toLowerCase());

		String xField = x;
		String yField = y;

		// validate parameters
		if (entityClass == null
				|| (xField == null && yField == null)
				|| !isAllowed(chartConfig.getAllowedXFieldChoices(), x)
		) {
			return ResponseEntity.badRequest().build();
		}

		// ensure x-field is set.
		if (xField == null) {
			xField = yField;
		}

		Period parsedGroupTimeBy = chartConfigurationService.resolveGroupTimeBy(chartConfig, groupTimeBy);
		LocalDate parsedStartDate = chartConfigurationService.resolveStartDate(chartConfig, startDate);
		LocalDate parsedEndDate = chartConfigurationService.resolveEndDate(chartConfig, endDate);

		ChartJsDataDTO chartData;
		if (chartConfig.getEntityName().equalsIgnoreCase("Incident")) {
			// Special case for incidents, where it should only show data for those that contains the specific Incident field selected
			if (incidentFieldId == null) {
				throw new NoSuchElementException("Incident field id is required");
			}
			if (!chartConfigurationService.isObligatoryIncidentField(incidentFieldId)) {
				return ResponseEntity.badRequest().build();
			}
			chartData = statisticService.generateIncidentChart(chartConfig.getType(), xField, yField, chartConfig.getAggregation(), parsedGroupTimeBy, chartConfig.getAllowedDateFieldChoices().stream().findFirst().orElse(null), parsedStartDate, parsedEndDate, incidentFieldId);
		}
		else {
			if (!isAllowed(chartConfig.getAllowedYFieldChoices(), y)) {
				return ResponseEntity.badRequest().build();
			}
			chartData = statisticService.generateChart(entityClass, chartConfig.getType(), xField, yField, chartConfig.getAggregation(), chartConfig.getOwnerOnly(), parsedGroupTimeBy, chartConfig.getAllowedDateFieldChoices().stream().findFirst().orElse(null), parsedStartDate, parsedEndDate);
		}

		return ResponseEntity.ok(ChartJsConfigDTO.builder()
				.title(chartConfig.getName())
				.type(chartConfig.getType())
				.data(chartData)
				.dateGrouping(parsedGroupTimeBy)
				.build());

	}

	// Felterne bliver til kolonner i forespørgslen, så kun dem diagrammet er konfigureret med må vælges.
	private static boolean isAllowed(final List<String> allowedFields, final String field) {
		return field == null || allowedFields.contains(field);
	}

}
