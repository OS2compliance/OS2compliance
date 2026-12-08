package dk.digitalidentity.dao.grid;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.grid.DBSOversightGrid;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
public class DBSOversightGridFilterTest extends BaseIntegrationTest {

	@Autowired private DBSOversightGridDao dbsOversightGridDao;
	@Autowired private AssetDao assetDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@Autowired private EntityManager entityManager;

	@Test
	public void supervisoryModelFilterMatchesAdditionalSupervisoryModels() {
		final ChoiceValue dbs = choiceValueDao.findByIdentifier(Constants.DBS_SUPERVISION_MODEL_IDENTIFIER_PREFIX).orElseThrow();
		final ChoiceValue nis2 = choiceValueDao.findByIdentifier("supervision-model-nis2-123456").orElseThrow();
		saveAsset("Tilsynsfilter med NIS 2 som yderligere", dbs, Set.of(nis2));
		saveAsset("Tilsynsfilter kun DBS", dbs, Set.of());
		// The view needs MariaDB's GROUP BY leniency, which the MySQL test container lacks
		entityManager.createNativeQuery("SET SESSION sql_mode = REPLACE(@@sql_mode, 'ONLY_FULL_GROUP_BY', '')").executeUpdate();

		var result = dbsOversightGridDao.findAllWithColumnSearch(Map.of("name", "Tilsynsfilter", "supervisoryModels", nis2.getCaption()),
				PageRequest.of(0, 50), DBSOversightGrid.class);

		assertThat(result.getContent()).extracting(DBSOversightGrid::getName).containsExactly("Tilsynsfilter med NIS 2 som yderligere");
	}

	private void saveAsset(final String name, final ChoiceValue supervisoryModel, final Set<ChoiceValue> additionalSupervisoryModels) {
		final Asset asset = new Asset();
		asset.setName(name);
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.NON_CRITICAL);
		asset.setDataProcessingAgreementStatus(DataProcessingAgreementStatus.YES);
		asset.setSupervisoryModel(supervisoryModel);
		asset.getAdditionalSupervisoryModels().addAll(additionalSupervisoryModels);
		assetDao.saveAndFlush(asset);
	}
}
