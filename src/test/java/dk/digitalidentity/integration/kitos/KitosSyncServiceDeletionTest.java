package dk.digitalidentity.integration.kitos;

import dk.digitalidentity.dao.KitosRolesDao;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.SettingsService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dk.digitalidentity.integration.kitos.KitosConstants.KITOS_USAGE_UUID_PROPERTY_KEY;
import static dk.digitalidentity.integration.kitos.KitosConstants.KITOS_UUID_PROPERTY_KEY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** An asset is only deactivated when Kitos answers 404 for its usage, or for its system when no listed usage points to it. */
@ExtendWith(MockitoExtension.class)
class KitosSyncServiceDeletionTest {

    @Mock private AssetService assetService;
    @Mock private SupplierService supplierService;
    @Mock private UserService userService;
    @Mock private SettingsService settingsService;
    @Mock private KitosRolesDao rolesDao;
    @Mock private ChoiceService choiceService;
    @Mock private KitosClientService kitosClientService;
    @Mock private PlatformTransactionManager transactionManager;

    @InjectMocks private KitosSyncService kitosSyncService;

    @BeforeEach
    void applySetActiveToAsset() {
        lenient().doAnswer(invocation -> {
            invocation.<Asset>getArgument(0).setActive(invocation.getArgument(1));
            return null;
        }).when(assetService).setActive(any(), anyBoolean());
    }

    @Test
    void usageMissingFromKitosIsDeactivatedOnlyWhenLookupConfirmsIt() {
        final UUID listedSystem = UUID.randomUUID();
        final UUID listedUsage = UUID.randomUUID();
        final UUID deletedUsage = UUID.randomUUID();
        final UUID skippedByPaging = UUID.randomUUID();
        final Asset listed = linkedAsset(listedSystem, listedUsage);
        final Asset deleted = linkedAsset(UUID.randomUUID(), deletedUsage);
        final Asset skipped = linkedAsset(UUID.randomUUID(), skippedByPaging);
        when(assetService.findWithProperty(KITOS_UUID_PROPERTY_KEY)).thenReturn(List.of(listed, deleted, skipped));
        when(kitosClientService.itSystemUsageExists(deletedUsage)).thenReturn(false);
        when(kitosClientService.itSystemUsageExists(skippedByPaging)).thenReturn(true);

        kitosSyncService.syncDeletions(Map.of(listedUsage, listedSystem));

        assertThat(deleted.isActive()).isFalse();
        assertThat(listed.isActive()).isTrue();
        assertThat(skipped.isActive()).isTrue();
    }

    @Test
    void systemIsDeactivatedOnlyWhenDeletedAndNoListedUsagePointsToIt() {
        final UUID deletedSystem = UUID.randomUUID();
        final UUID existingSystem = UUID.randomUUID();
        final UUID systemMigratedFrom = UUID.randomUUID();
        final UUID migratedUsage = UUID.randomUUID();
        final Asset deleted = linkedAsset(deletedSystem, null);
        final Asset existing = linkedAsset(existingSystem, null);
        final Asset migrated = linkedAsset(systemMigratedFrom, migratedUsage);
        when(assetService.findWithProperty(KITOS_UUID_PROPERTY_KEY)).thenReturn(List.of(deleted, existing, migrated));
        when(kitosClientService.itSystemExists(deletedSystem)).thenReturn(false);
        when(kitosClientService.itSystemExists(existingSystem)).thenReturn(true);
        when(kitosClientService.itSystemExists(systemMigratedFrom)).thenReturn(false);

        kitosSyncService.syncDeletions(Map.of(migratedUsage, UUID.randomUUID()));

        assertThat(deleted.isActive()).isFalse();
        assertThat(existing.isActive()).isTrue();
        assertThat(migrated.isActive()).isFalse();
    }

    private Asset linkedAsset(final UUID systemUuid, final UUID usageUuid) {
        final Asset asset = new Asset();
        asset.setActive(true);
        addProperty(asset, KITOS_UUID_PROPERTY_KEY, systemUuid);
        if (usageUuid != null) {
            addProperty(asset, KITOS_USAGE_UUID_PROPERTY_KEY, usageUuid);
        }
        return asset;
    }

    // Lenient: a wrongly deactivated asset must still be found, or the assertion on it would pass by accident.
    private void addProperty(final Asset asset, final String key, final UUID value) {
        asset.getProperties().add(Property.builder().key(key).value(value.toString()).entity(asset).build());
        lenient().when(assetService.findByProperty(key, value.toString())).thenReturn(Optional.of(asset));
    }
}
