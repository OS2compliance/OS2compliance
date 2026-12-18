package dk.digitalidentity.controller.rest.statistic;

import dk.digitalidentity.security.Roles;
import dk.digitalidentity.statistic.StatisticService;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfiguration;
import dk.digitalidentity.statistic.model.ChartConfiguration.ChartConfigurationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Akserne bliver til kolonner i forespørgslen, så kun felter fra diagrammets konfiguration må komme igennem.
 */
class StatisticRestControllerTest {
	private static final long RISK_CHART = 1L;
	private static final long INCIDENT_CHART = 2L;
	private static final long OBLIGATORY_FIELD = 10L;
	private static final long OTHER_FIELD = 11L;

	private final StatisticService statisticService = mock(StatisticService.class);
	private final ChartConfigurationService chartConfigurationService = mock(ChartConfigurationService.class);
	private final StatisticRestController controller = new StatisticRestController(statisticService, chartConfigurationService);

	@BeforeEach
	void setUp() {
		when(chartConfigurationService.findById(RISK_CHART)).thenReturn(Optional.of(ChartConfiguration.builder()
				.entityName("ThreatAssessment").allowedXFieldChoices(List.of("assessment")).allowedYFieldChoices(List.of("assessment")).build()));
		when(chartConfigurationService.findById(INCIDENT_CHART)).thenReturn(Optional.of(ChartConfiguration.builder()
				.entityName("Incident").allowedXFieldChoices(List.of("incident_createdAt")).build()));
		when(chartConfigurationService.isObligatoryIncidentField(OBLIGATORY_FIELD)).thenReturn(true);
		SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("test", null,
				List.of(new SimpleGrantedAuthority(Roles.SECTION_RISK_ASSESSMENT), new SimpleGrantedAuthority(Roles.SECTION_INCIDENT))));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void configuredFieldsAreCharted() {
		assertThat(controller.getChart(RISK_CHART, "assessment", null, null, null, null, null).getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(controller.getChart(INCIDENT_CHART, "incident_createdAt", "felt", null, null, null, OBLIGATORY_FIELD).getStatusCode()).isEqualTo(HttpStatus.OK);
	}

	@Test
	void fieldsOutsideConfigurationAreRejected() {
		assertThat(controller.getChart(RISK_CHART, "comment", null, null, null, null, null).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(controller.getChart(RISK_CHART, "assessment", "comment", null, null, null, null).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(controller.getChart(INCIDENT_CHART, "incident_createdAt", "felt", null, null, null, OTHER_FIELD).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		verifyNoInteractions(statisticService);
	}
}
