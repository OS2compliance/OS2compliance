package dk.digitalidentity.controller.api;

import dk.digitalidentity.exception.LockedFieldsException;
import dk.digitalidentity.integration.kitos.KitosConstants;
import dk.digitalidentity.mapping.AssetMapper;
import dk.digitalidentity.model.api.AssetCreateEO;
import dk.digitalidentity.model.api.AssetEO;
import dk.digitalidentity.model.api.AssetFieldEO;
import dk.digitalidentity.model.api.AssetUpdateEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.SupplierWriteEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.ArchiveDuty;
import dk.digitalidentity.model.entity.enums.AssetStatus;
import dk.digitalidentity.model.entity.enums.ContainsAITechnologyEnum;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.DataProcessingAgreementStatus;
import dk.digitalidentity.model.entity.enums.NextInspection;
import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.security.SecurityUtil.ApiClientIdentity;
import dk.digitalidentity.service.AssetFieldOwnershipService;
import dk.digitalidentity.service.AssetFieldOwnershipService.Client;
import dk.digitalidentity.service.AssetFieldOwnershipService.FieldOwner;
import dk.digitalidentity.service.AssetService;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.SupplierService;
import dk.digitalidentity.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.util.NullSafe.nullSafe;

@RestController
@RequestMapping(value = "/api/v1/assets")
@Tag(name = "Assets resource")
@RequiredArgsConstructor
public class AssetApiController {
    private final AssetService assetService;
    private final AssetMapper assetMapper;
    private final UserService userService;
    private final SupplierService supplierService;
    private final ChoiceService choiceService;
    private final AssetFieldOwnershipService assetFieldOwnershipService;

    @Operation(summary = "Fetch an asset")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Get an asset"),
        @ApiResponse(responseCode = "404", description = "Asset not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
    })
    @GetMapping(value = "{id}", produces = "application/json")
    public AssetEO read(@PathVariable final Long id) {
        final Asset asset = assetService.get(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset not found"));
        return toEO(asset);
    }

    @Operation(summary = "List all assets")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "All assets"),
        @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
    })
    @GetMapping(produces = "application/json")
    public PageEO<AssetEO> list(@Parameter(description = "Page size to fetch, max is 500")  @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
                                @Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
        final Page<Asset> assets = assetService.getPagedNonDeleted(pageSize, page);
        final PageEO<AssetEO> assetsEO = assetMapper.toEO(assets);
        addFieldOwners(assets.getContent(), assetsEO.getContent());
        return assetsEO;
    }

	@Operation(summary = "Create a new asset", description = "Properties prefixed kitos_ and old_kitos_usage_uuid belong to OS2kitos and cannot be set through the API.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created asset"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public AssetEO create(@Valid @RequestBody final AssetCreateEO assetCreateEO) {
		final List<User> responsibleUsers = userService.findAllByUuids(nullSafe(() -> assetCreateEO.getSystemOwners().stream().map(s -> s.getUuid()).collect(Collectors.toSet())));
		final ApiClientIdentity apiClient = currentApiClient();
		final Asset asset = assetMapper.fromEO(assetCreateEO);
		asset.setActive(!Boolean.FALSE.equals(assetCreateEO.getActive()));
		asset.setResponsibleUsers(responsibleUsers);
		asset.setOperationResponsibleUsers(operationResponsibleUsers(assetCreateEO.getOperationResponsibleUsers(), List.of()));
		// The mapper leaves these null (rather than empty) whenever the corresponding
		// field is omitted from the request, instead of the entity's normal empty-collection defaults.
		asset.setManagers(new ArrayList<>());
		if (asset.getProperties() == null) {
			asset.setProperties(new HashSet<>());
		}
		requireKitosPropertiesAsRead(asset.getProperties(), Set.of());
		asset.getProperties().forEach(property -> property.setEntity(asset));
		if (asset.getProductLinks() == null) {
			asset.setProductLinks(new ArrayList<>());
		}
		asset.getProductLinks().forEach(link -> link.setAsset(asset));
		if (assetCreateEO.getAssetType() != null) {
			assetService.setAssetType(assetCreateEO.getAssetType(), asset);
		}
		assetService.setAssetCategory(assetCreateEO.getAssetCategory(), asset);
		if (assetCreateEO.getResponsibleUsers() != null) {
			addManagers(assetCreateEO.getResponsibleUsers(), asset);
		}
		if (assetCreateEO.getSupplier() != null) {
			setSupplier(assetCreateEO.getSupplier(), asset);
		}
		if (assetCreateEO.getSubSuppliers() != null) {
			addSubSuppliers(assetCreateEO.getSubSuppliers(), asset);
		}
		if (assetCreateEO.getDepartments() != null) {
			assetService.setDepartments(assetCreateEO.getDepartments(), asset);
		} else {
			asset.setDepartments(new ArrayList<>());
		}
		final Asset created = assetService.create(asset);
		toOwnableFields(assetCreateEO.getMaintainedFields())
				.ifPresent(maintained -> assetFieldOwnershipService.maintain(created, apiClient.id(), maintained));
		return toEO(created);
	}

    @Operation(summary = "Update an asset", description = "Updates an asset, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>"
        + "<br>The fields in lockedFields are maintained by another system, OS2kitos included. Send them as read: a call that changes or maintains one of them is rejected with 422."
        + " On an asset from OS2kitos, name, criticality and archive can be changed but not maintained, as OS2kitos may write them. Properties prefixed kitos_ and old_kitos_usage_uuid belong to OS2kitos: they are kept when left out and can only be sent back as read.")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
        @ApiResponse(responseCode = "404", description = "Asset not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
        @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
        @ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
        @ApiResponse(responseCode = "422", description = "Changes or maintains a field that another system maintains", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
    })
    @PutMapping(value = "{id}", consumes = "application/json")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable final Long id, @Valid @RequestBody final AssetUpdateEO assetUpdateEO) {
        final Asset asset = assetService.get(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (asset.getVersion() != assetUpdateEO.getVersion()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
        }
        final Set<Property> properties = assetMapper.fromEO(assetUpdateEO.getProperties());
        requireKitosPropertiesAsRead(properties, asset.getProperties());
        final ApiClientIdentity apiClient = currentApiClient();
        final Map<OwnableAssetField, FieldOwner> locked = assetFieldOwnershipService.lockedForCurrentUser(asset);
        final Map<OwnableAssetField, FieldOwner> unclaimable = assetFieldOwnershipService.unclaimable(asset, locked);
        final Map<OwnableAssetField, Object> before = OwnableAssetField.valuesOf(asset);
        final ChoiceList assetTypeChoiceList = choiceService.findChoiceList("asset-type")
            .orElseThrow( () ->new ResponseStatusException(HttpStatus.BAD_REQUEST, "No asset types found"));
		final ChoiceList supervisoryModelChoiceList = choiceService.findChoiceList("supervision-model")
				.orElseThrow( () ->new ResponseStatusException(HttpStatus.BAD_REQUEST, "No supervision models found"));
        final ChoiceValue assetType = assetTypeChoiceList.getValues().stream()
            .filter(value -> value.getIdentifier().equals(assetUpdateEO.getAssetType().getIdentifier()) )
            .findAny()
            .orElseThrow(() ->new ResponseStatusException(HttpStatus.BAD_REQUEST, "AssetType identifier is not valid"));
		final ChoiceValue superVisoryModelValue = assetUpdateEO.getSupervisoryModel() == null ? null : supervisoryModelChoiceList.getValues().stream()
						.filter(choiceValue -> choiceValue.getIdentifier().equals(assetUpdateEO.getSupervisoryModel().getIdentifier()))
						.findAny()
						.orElseThrow(() ->new ResponseStatusException(HttpStatus.BAD_REQUEST, "SupervisoryModel identifier is not valid"));

        asset.setName(assetUpdateEO.getName());
        asset.setResponsibleUsers(requestedUsers(uuids(assetUpdateEO.getSystemOwners()), asset.getResponsibleUsers()));
        asset.setDescription(assetUpdateEO.getDescription());
        asset.setAssetType(assetType);
        asset.setDataProcessingAgreementStatus(nullSafe(() -> DataProcessingAgreementStatus.valueOf(assetUpdateEO.getDataProcessingAgreementStatus().name())));
        asset.setDataProcessingAgreementDate(assetUpdateEO.getDataProcessingAgreementDate());
        asset.setDataProcessingAgreementLink(assetUpdateEO.getDataProcessingAgreementLink());
        asset.setSupervisoryModel(superVisoryModelValue);
        asset.setNextInspection(nullSafe(() -> NextInspection.valueOf(assetUpdateEO.getNextInspection().name())));
        asset.setNextInspectionDate(assetUpdateEO.getNextInspectionDate());
        asset.setAssetStatus(nullSafe(() -> AssetStatus.valueOf(assetUpdateEO.getAssetStatus().name())));
        asset.setCriticality(nullSafe(() -> Criticality.valueOf(assetUpdateEO.getCriticality().name())));
		assetService.setAssetCategory(assetUpdateEO.getAssetCategory(), asset);
        asset.setSociallyCritical(assetUpdateEO.isSociallyCritical());
        asset.setEmergencyPlanLink(assetUpdateEO.getEmergencyPlanLink());
        asset.setReEstablishmentPlanLink(assetUpdateEO.getReEstablishmentPlanLink());
        asset.setContractLink(assetUpdateEO.getContractLink());
        asset.setContractDate(assetUpdateEO.getContractDate());
        asset.setContractTermination(assetUpdateEO.getContractTermination());
        asset.setTerminationNotice(assetUpdateEO.getTerminationNotice());
        asset.setArchive(ArchiveDuty.fromApiEnum(assetUpdateEO.getArchive()));
		// Older clients do not send these, so leaving them out keeps what is stored
		if (assetUpdateEO.getOperationResponsibleUsers() != null) {
			asset.setOperationResponsibleUsers(operationResponsibleUsers(assetUpdateEO.getOperationResponsibleUsers(), asset.getOperationResponsibleUsers()));
		}
		if (assetUpdateEO.getAiStatus() != null) {
			asset.setAiStatus(ContainsAITechnologyEnum.valueOf(assetUpdateEO.getAiStatus().name()));
		}
		if (assetUpdateEO.getDepartments() != null) {
			assetService.setDepartments(assetUpdateEO.getDepartments(), asset);
		}
		if (assetUpdateEO.getSupplier() != null) {
			setSupplier(assetUpdateEO.getSupplier(), asset);
		} else {
			asset.setSupplier(null);
		}
        asset.getManagers().clear();
        if (assetUpdateEO.getResponsibleUsers() != null) {
            addManagers(assetUpdateEO.getResponsibleUsers(), asset);
        }
        // A sub supplier that stays keeps what is entered on it in the UI, which the API does not carry
        final List<SupplierWriteEO> subSuppliers = assetUpdateEO.getSubSuppliers() != null ? assetUpdateEO.getSubSuppliers() : List.of();
        final Set<Long> requested = subSuppliers.stream().map(SupplierWriteEO::getId).collect(Collectors.toSet());
        final Set<Long> linked = new HashSet<>();
        final Iterator<AssetSupplierMapping> rows = asset.getSuppliers().iterator();
        while (rows.hasNext()) {
            final Long supplierId = rows.next().getSupplier().getId();
            if (!requested.contains(supplierId) || linked.contains(supplierId)) {
                rows.remove();
            } else {
                linked.add(supplierId);
            }
        }
        final Map<Long, SupplierWriteEO> missing = new LinkedHashMap<>();
        subSuppliers.stream().filter(s -> !linked.contains(s.getId())).forEach(s -> missing.putIfAbsent(s.getId(), s));
        addSubSuppliers(new ArrayList<>(missing.values()), asset);
		asset.replaceProductLinks(assetUpdateEO.getProductLinks() != null ? assetUpdateEO.getProductLinks() : List.of());
		// The stored properties of OS2kitos are kept, as they may only be sent back unchanged or left out
		asset.getProperties().removeIf(property -> !KitosConstants.isKitosProperty(property.getKey()));
		properties.removeIf(property -> KitosConstants.isKitosProperty(property.getKey()));
		properties.forEach(property -> property.setEntity(asset));
		asset.getProperties().addAll(properties);

		final Map<OwnableAssetField, Object> after = OwnableAssetField.valuesOf(asset);
		if (assetUpdateEO.getActive() != null) {
			after.put(OwnableAssetField.ACTIVE, assetUpdateEO.getActive());
		}
		final Optional<Set<OwnableAssetField>> maintained = toOwnableFields(assetUpdateEO.getMaintainedFields());
		final Map<OwnableAssetField, FieldOwner> violations = new EnumMap<>(OwnableAssetField.class);
		unclaimable.forEach((field, owner) -> {
			final boolean changed = locked.containsKey(field) && !Objects.equals(before.get(field), after.get(field));
			if (changed || maintained.map(fields -> fields.contains(field)).orElse(false)) {
				violations.put(field, owner);
			}
		});
		if (!violations.isEmpty()) {
			throw new LockedFieldsException(violations);
		}
		maintained.ifPresent(fields -> assetFieldOwnershipService.maintain(asset, apiClient.id(), fields));
		// Last, as deactivating sends a mail that a later rejection of the request would not take back
		if (assetUpdateEO.getActive() != null) {
			assetService.setActive(asset, assetUpdateEO.getActive());
		}
    }

    @Operation(summary = "Delete an asset", description = "Deletes an asset")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
        @ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
        @ApiResponse(responseCode = "404", description = "Asset not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
    })
    @DeleteMapping(value = "{id}")
    @Transactional
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable final Long id) {
        final Asset asset = assetService.get(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asset not found"));
        assetService.delete(asset);
    }

    private AssetEO toEO(final Asset asset) {
        final AssetEO assetEO = assetMapper.toEO(asset);
        addFieldOwners(List.of(asset), List.of(assetEO));
        return assetEO;
    }

    private void addFieldOwners(final List<Asset> assets, final List<AssetEO> assetsEO) {
        final long apiClientId = currentApiClient().id();
        final Map<Long, Map<OwnableAssetField, FieldOwner>> owners = assetFieldOwnershipService.owners(assets);
        for (int i = 0; i < assets.size(); i++) {
            final Asset asset = assets.get(i);
            final Map<OwnableAssetField, FieldOwner> assetOwners = owners.get(asset.getId());
            assetsEO.get(i).setMaintainedFields(assetOwners.entrySet().stream()
                .filter(owner -> owner.getValue() instanceof Client client && client.apiClientId() == apiClientId)
                .map(owner -> AssetFieldEO.of(owner.getKey()))
                .toList());
            assetsEO.get(i).setLockedFields(AssetFieldOwnershipService.lockedForApiClient(assetOwners, apiClientId).keySet().stream()
                .map(AssetFieldEO::of)
                .toList());
        }
    }

    // They decide the fields OS2kitos maintains, so only the synchronization with OS2kitos may change them
    private static void requireKitosPropertiesAsRead(final Set<Property> sent, final Set<Property> stored) {
        final boolean changed = sent.stream()
            .filter(property -> KitosConstants.isKitosProperty(property.getKey()))
            .anyMatch(property -> stored.stream().noneMatch(kept -> kept.getKey().equals(property.getKey()) && Objects.equals(kept.getValue(), property.getValue())));
        if (changed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Properties prefixed kitos_ and old_kitos_usage_uuid belong to OS2kitos and can only be sent back as read");
        }
    }

    private static ApiClientIdentity currentApiClient() {
        return SecurityUtil.getApiClient().orElseThrow(() -> new IllegalStateException("The API is only called with an API key"));
    }

    // Empty when the client leaves the list out, which keeps the fields it maintains
    private static Optional<Set<OwnableAssetField>> toOwnableFields(final List<AssetFieldEO> fields) {
        if (fields == null) {
            return Optional.empty();
        }
        final Set<OwnableAssetField> ownable = EnumSet.noneOf(OwnableAssetField.class);
        fields.forEach(field -> ownable.add(field.getField()));
        return Optional.of(ownable);
    }

    // A user linked before being deactivated is kept, so sending back what was read does not drop them
    private List<User> requestedUsers(final Set<String> uuids, final List<User> current) {
        final List<User> users = current.stream().filter(user -> uuids.contains(user.getUuid())).collect(Collectors.toCollection(ArrayList::new));
        userService.findAllByUuids(uuids).stream().filter(user -> !users.contains(user)).forEach(users::add);
        return users;
    }

    private void addSubSuppliers(final List<SupplierWriteEO> assetUpdateEO, final Asset asset) {
        assetUpdateEO.stream()
            .map(s -> Optional.ofNullable(s.getId()).flatMap(supplierService::get)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sub supplier not found")))
            .map(s -> AssetSupplierMapping.builder()
                .asset(asset)
                .supplier(s)
                .build())
            .forEach(s -> asset.getSuppliers().add(s));
    }

    private List<User> operationResponsibleUsers(final List<UserWriteEO> requested, final List<User> current) {
        final Set<String> uuids = uuids(requested);
        final List<User> users = requestedUsers(uuids, current);
        if (users.size() != uuids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Operation responsible user not found");
        }
        return users;
    }

    private static Set<String> uuids(final List<UserWriteEO> users) {
        return users == null ? Set.of() : users.stream().map(UserWriteEO::getUuid).collect(Collectors.toSet());
    }

    private void addManagers(final List<UserWriteEO> assetCreateEO, final Asset asset) {
        final List<User> a = assetCreateEO.stream()
            .map(r -> userService.get(r.getUuid()).orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible user not found")))
            .toList();
        asset.getManagers().addAll(a);
    }

    private void setSupplier(final SupplierWriteEO assetCreateEO, final Asset asset) {
        final Supplier supplier = supplierService.get(assetCreateEO.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier not found"));
        asset.setSupplier(supplier);
    }

}
