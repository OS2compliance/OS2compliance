package dk.digitalidentity.controller.mvc;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.ThreatAssessmentResponseDao;
import dk.digitalidentity.dao.ThreatCatalogDao;
import dk.digitalidentity.dao.ThreatCatalogThreatDao;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatAssessmentResponse;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.model.entity.enums.ThreatAssessmentType;
import dk.digitalidentity.model.entity.enums.modules.FieldModule;
import dk.digitalidentity.service.FieldVisibilityService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Hidden risk assessment fields are rendered with d-none, not left out: the edit dialog posts the whole form,
 * and the threat rows keep their fold classes.
 */
@Transactional
@AutoConfigureMockMvc
public class RiskViewFieldVisibilityTest extends BaseIntegrationTest {
	@Autowired private MockMvc mockMvc;
	@Autowired private ThreatCatalogDao catalogDao;
	@Autowired private ThreatCatalogThreatDao threatDao;
	@Autowired private ThreatAssessmentDao assessmentDao;
	@Autowired private ThreatAssessmentResponseDao responseDao;
	@Autowired private FieldVisibilityService fieldVisibilityService;
	@PersistenceContext private EntityManager em;

	private long assessmentId;

	@BeforeEach
	void setup() {
		final ThreatCatalog newCatalog = new ThreatCatalog();
		newCatalog.setIdentifier("synlighed-katalog");
		newCatalog.setName("Synlighedskatalog");
		final ThreatCatalog catalog = catalogDao.saveAndFlush(newCatalog);

		final ThreatCatalogThreat newThreat = new ThreatCatalogThreat();
		newThreat.setIdentifier("synlighed-trussel");
		newThreat.setThreatCatalog(catalog);
		newThreat.setThreatType("En type");
		newThreat.setDescription("En trussel");
		newThreat.setSortKey(1L);
		final ThreatCatalogThreat threat = threatDao.saveAndFlush(newThreat);

		final ThreatAssessment assessment = new ThreatAssessment();
		assessment.setName("Synlighedsvurdering");
		assessment.setThreatAssessmentType(ThreatAssessmentType.SCENARIO);
		assessment.setRegistered(true);
		assessment.setThreatCatalogs(new ArrayList<>(List.of(catalog)));
		assessment.setPresentAtMeeting(new ArrayList<>());
		assessment.setComment("Gemt kommentar");
		assessmentDao.save(assessment);

		final ThreatAssessmentResponse response = new ThreatAssessmentResponse();
		response.setName("En trussel");
		response.setThreatAssessment(assessment);
		response.setThreatCatalogThreat(threat);
		response.setProblem("Gemt problemstilling");
		responseDao.save(response);

		em.flush();
		em.clear();
		assessmentId = assessment.getId();
	}

	@Test
	public void hiddenFieldsAreRenderedHiddenWithTheirValue() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.THREAT_ASSESSMENT, List.of("problem", "comment"));

		mockMvc.perform(get("/risks/{id}", assessmentId))
				.andExpect(status().isOk())
				// the threat row keeps its fold classes next to d-none, and its value
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"categoryRow0 rowId\\d+ d-none\">\\s*<td class=\"riskViewTh\">Problemstilling</td>.*?>Gemt problemstilling</textarea>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<tr class=\"categoryRow0 rowId\\d+ \">\\s*<td class=\"riskViewTh\">Uddybning af risikohåndtering</td>.*")))
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"mb-4 mt-4 d-none\">\\s*<h5>Kommentar</h5>.*?>Gemt kommentar</textarea>.*")));
	}

	@Test
	public void editDialogKeepsTheHiddenFieldInTheForm() throws Exception {
		fieldVisibilityService.setHiddenKeys(FieldModule.THREAT_ASSESSMENT, List.of("presentAtMeeting"));

		mockMvc.perform(get("/risks/{id}/edit", assessmentId))
				.andExpect(status().isOk())
				.andExpect(content().string(matchesPattern("(?s).*<div class=\"row mt-3 d-none\">\\s*<label for=\"editPresentAtMeetingSelect\".*?name=\"presentAtMeeting\".*")));
	}
}
