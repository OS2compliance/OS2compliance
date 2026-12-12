package dk.digitalidentity.controller.api;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.dao.OrganisationUnitDao;
import dk.digitalidentity.dao.SupplierDao;
import dk.digitalidentity.dao.UserDao;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetProductLink;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.service.ApiClientService;
import dk.digitalidentity.service.AssetService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
public class AssetApiListTest extends BaseIntegrationTest {
	private static final int ASSETS = 20;

	@Autowired private MockMvc mockMvc;
	@MockitoBean private ApiClientService apiClientService;
	@Autowired private AssetService assetService;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private SupplierDao supplierDao;
	@Autowired private UserDao userDao;
	@Autowired private OrganisationUnitDao organisationUnitDao;
	@PersistenceContext private EntityManager em;

	@Test
	public void listDoesNotQueryPerAsset() throws Exception {
		doReturn(Optional.of(new ApiClient())).when(apiClientService).getClientByApiKey(anyString());
		for (int i = 0; i < ASSETS; i++) {
			asset(i);
		}
		em.flush();
		em.clear();

		final Statistics statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
		statistics.clear();
		statistics.setStatisticsEnabled(true);
		try {
			mockMvc.perform(get("/api/v1/assets").param("pageSize", "500").header("ApiKey", "dummy"))
					.andExpect(status().isOk());
			assertThat(statistics.getPrepareStatementCount()).isLessThan(ASSETS);
		} finally {
			statistics.setStatisticsEnabled(false);
		}
	}

	private void asset(final int i) {
		final User user = new User();
		user.setName("Bruger " + i);
		user.setActive(true);
		final Supplier supplier = new Supplier();
		supplier.setName("Leverandør " + i);

		final Asset asset = new Asset();
		asset.setName("Aktiv " + i);
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		asset.setSupplier(supplierDao.save(supplier));
		asset.setOversightResponsibleUser(userDao.save(user));
		asset.getResponsibleUsers().add(user);
		asset.getManagers().add(user);
		asset.setDepartments(new ArrayList<>(List.of(organisationUnitDao.save(OrganisationUnit.builder().uuid("ou-" + i).name("Afdeling " + i).active(true).build()))));
		asset.getProductLinks().add(new AssetProductLink(null, "https://example.org/" + i, asset));
		asset.getProperties().add(Property.builder().key("nøgle").value("værdi " + i).entity(asset).build());
		assetService.create(asset);
	}
}
