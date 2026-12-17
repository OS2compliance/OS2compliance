package dk.digitalidentity.service;

import dk.digitalidentity.BaseIntegrationTest;
import dk.digitalidentity.Constants;
import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.dao.AssetDao;
import dk.digitalidentity.dao.AssetFieldOwnerDao;
import dk.digitalidentity.dao.ChoiceValueDao;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.model.entity.ApiClient;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetFieldOwner;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.service.AssetFieldOwnershipService.Client;
import dk.digitalidentity.service.AssetFieldOwnershipService.FieldOwner;
import dk.digitalidentity.service.AssetFieldOwnershipService.Kitos;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

@Transactional
public class AssetFieldOwnershipServiceTest extends BaseIntegrationTest {
	@Autowired private AssetFieldOwnershipService assetFieldOwnershipService;
	@Autowired private AssetFieldOwnerDao assetFieldOwnerDao;
	@Autowired private ApiClientDao apiClientDao;
	@Autowired private AssetDao assetDao;
	@Autowired private ChoiceValueDao choiceValueDao;
	@PersistenceContext private EntityManager em;

	@Test
	public void kitosKeepsItsFieldsWhenAnApiClientMaintainsTheSameField() {
		final Asset asset = assetDao.save(kitosAsset(KitosConstants.KITOS_UUID_PROPERTY_KEY));
		final ApiClient client = apiClientDao.save(ApiClient.builder().build());
		assetFieldOwnerDao.save(AssetFieldOwner.builder().assetId(asset.getId()).field(OwnableAssetField.DESCRIPTION).apiClient(client).build());
		assetFieldOwnerDao.save(AssetFieldOwner.builder().assetId(asset.getId()).field(OwnableAssetField.EMERGENCY_PLAN_LINK).apiClient(client).build());
		assetFieldOwnerDao.save(AssetFieldOwner.builder().assetId(asset.getId()).field(OwnableAssetField.NAME).apiClient(client).build());
		em.flush();
		em.clear();

		final Map<OwnableAssetField, FieldOwner> owners = assetFieldOwnershipService.owners(List.of(assetDao.findById(asset.getId()).orElseThrow())).get(asset.getId());

		assertInstanceOf(Kitos.class, owners.get(OwnableAssetField.DESCRIPTION));
		assertEquals(client.getId(), assertInstanceOf(Client.class, owners.get(OwnableAssetField.EMERGENCY_PLAN_LINK)).apiClientId());
		// OS2kitos writes the name, so no one else can maintain it, though it stays editable here
		assertFalse(owners.containsKey(OwnableAssetField.NAME));
	}

	@Test
	public void kitosOwnsActiveOnlyForAnItSystemUsage() {
		final Asset usage = assetDao.save(kitosAsset(KitosConstants.KITOS_UUID_PROPERTY_KEY, KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY));
		final Asset system = assetDao.save(kitosAsset(KitosConstants.KITOS_UUID_PROPERTY_KEY));

		final Map<Long, Map<OwnableAssetField, FieldOwner>> owners = assetFieldOwnershipService.owners(List.of(usage, system));

		assertInstanceOf(Kitos.class, owners.get(usage.getId()).get(OwnableAssetField.ACTIVE));
		assertFalse(owners.get(system.getId()).containsKey(OwnableAssetField.ACTIVE));
	}

	private Asset kitosAsset(final String... kitosPropertyKeys) {
		final Asset asset = new Asset();
		asset.setName("Aktiv fra OS2kitos");
		asset.setAssetType(choiceValueDao.findByIdentifier(Constants.CHOICE_LIST_ASSET_IT_SYSTEM_TYPE_ID).orElseThrow());
		asset.setAssetStatus(AssetStatus.NOT_STARTED);
		asset.setAiStatus(ContainsAITechnologyEnum.UNDECIDED);
		asset.setCriticality(Criticality.CRITICAL);
		for (final String key : kitosPropertyKeys) {
			final Property property = new Property();
			property.setKey(key);
			property.setValue(UUID.randomUUID().toString());
			property.setEntity(asset);
			asset.getProperties().add(property);
		}
		return asset;
	}
}
