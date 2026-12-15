package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.AssetCreateEO;
import dk.digitalidentity.model.api.AssetEO;
import dk.digitalidentity.model.api.AssetTypeEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.PropertyEO;
import dk.digitalidentity.model.api.SupplierShallowEO;
import dk.digitalidentity.model.api.SupplierWriteEO;
import dk.digitalidentity.model.api.UserEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.dto.BadgeDTO;
import dk.digitalidentity.model.dto.TagDTO;
import dk.digitalidentity.model.dto.enums.AllowedAction;
import dk.digitalidentity.model.entity.enums.AiRiskFactor;
import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.AssetProductLink;
import dk.digitalidentity.model.entity.AssetSupplierMapping;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.Property;
import dk.digitalidentity.model.entity.Supplier;
import dk.digitalidentity.model.entity.Tag;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.StandardAssetCategory;
import dk.digitalidentity.model.entity.grid.AssetGrid;
import dk.digitalidentity.security.Roles;
import dk.digitalidentity.security.SecurityUtil;
import dk.digitalidentity.service.tag.TagService;
import org.apache.commons.lang3.BooleanUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dk.digitalidentity.Constants.DK_DATE_FORMATTER;
import static dk.digitalidentity.Constants.LOCAL_TZ_ID;
import static dk.digitalidentity.util.NullSafe.nullSafe;


@SuppressWarnings("Convert2MethodRef")
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR, uses = {AssetTypeResolver.class})
public interface AssetMapper {

    default OffsetDateTime map(final LocalDateTime value) {
        if (value == null) {
            return null;
        }
        return value.atZone(LOCAL_TZ_ID).toOffsetDateTime();
    }

    default AssetDTO toDTO(final AssetGrid assetGrid, Map<Long, Tag> tagsById) {
		List<TagDTO> tags = TagService.toTagDTO(assetGrid.getTagIds(), tagsById).stream().sorted(Comparator.comparing(TagDTO::getLabel)).toList();

        AssetDTO assetDTO = AssetDTO.builder()
            .id(assetGrid.getId())
            .name(assetGrid.getName())
            .supplier(nullSafe(assetGrid::getSupplier))
            .assetType(assetGrid.getAssetType())
            .ownedByUsers(nullSafe(assetGrid::getResponsibleUserNames))
            .responsibleUsers(nullSafe(assetGrid::getManagerUserNames))
            .updatedAt(nullSafe(() -> assetGrid.getUpdatedAt().format(DK_DATE_FORMATTER)))
            .assessment(nullSafe(() -> assetGrid.getAssessment().getMessage()))
            .assessmentOrder(assetGrid.getAssessmentOrder())
            .assetStatus(nullSafe(() -> assetGrid.getAssetStatus().getMessage()))
			.assetCategory(assetGrid.getAssetCategory())
			.assetCategoryOrder(nullSafe(assetGrid::getAssetCategoryOrder))

            .kitos(nullSafe(() -> BooleanUtils.toStringTrueFalse(assetGrid.isKitos() || assetGrid.isOldKitos())))
			.registers(nullSafe(assetGrid::getRegisters))
            .hasThirdCountryTransfer(assetGrid.isHasThirdCountryTransfer())
			.oldKitos(assetGrid.isOldKitos())
			.active(assetGrid.isActive())
			.lastOversightDate(assetGrid.getLastOversightDate())
			.tags(tags)
			// Risk assessment fields
			.avgProbability(assetGrid.getAvgProbability())
			.avgConsequenceOverall(assetGrid.getAvgConsequenceOverall())
			.avgConsequenceConfidentialityRegistered(assetGrid.getAvgConsequenceConfidentialityRegistered())
			.avgConsequenceConfidentialityOrganisation(assetGrid.getAvgConsequenceConfidentialityOrganisation())
			.avgConsequenceConfidentialitySociety(assetGrid.getAvgConsequenceConfidentialitySociety())
			.avgConsequenceIntegrityRegistered(assetGrid.getAvgConsequenceIntegrityRegistered())
			.avgConsequenceIntegrityOrganisation(assetGrid.getAvgConsequenceIntegrityOrganisation())
			.avgConsequenceIntegritySociety(assetGrid.getAvgConsequenceIntegritySociety())
			.avgConsequenceAvailabilityRegistered(assetGrid.getAvgConsequenceAvailabilityRegistered())
			.avgConsequenceAvailabilityOrganisation(assetGrid.getAvgConsequenceAvailabilityOrganisation())
			.avgConsequenceAvailabilitySociety(assetGrid.getAvgConsequenceAvailabilitySociety())
			.avgConsequenceAuthenticitySociety(assetGrid.getAvgConsequenceAuthenticitySociety())
			.threatTypeList(assetGrid.getThreatTypeList())
			.catalogList(assetGrid.getCatalogList())
			.riskScore(assetGrid.getRiskScore())
			.departments(nullSafe(assetGrid::getDepartmentNames))
			.description(nullSafe(assetGrid::getDescription))
			.operationResponsibleUsers(nullSafe(assetGrid::getOperationResponsibleUserNames))
			.criticality(nullSafe(() -> assetGrid.getCriticality().getMessage()))
			.criticalityOrder(assetGrid.getCriticalityOrder())
			.sociallyCritical(assetGrid.isSociallyCritical())
			.aiStatus(nullSafe(() -> assetGrid.getAiStatus().getDanishName()))
			.aiRiskFactor(nullSafe(() -> toBadge(assetGrid.getAiRiskFactor())))
			.aiRiskFactorOrder(assetGrid.getAiRiskFactorOrder())
			.contractDate(assetGrid.getContractDate())
			.contractTermination(assetGrid.getContractTermination())
			.terminationNotice(nullSafe(assetGrid::getTerminationNotice))
			.dataProcessingAgreementStatus(nullSafe(() -> assetGrid.getDataProcessingAgreementStatus().getMessage()))
			.dataProcessingAgreementDate(assetGrid.getDataProcessingAgreementDate())
			.securityMeasuresStatus(nullSafe(() -> assetGrid.getAssetMeasureStatus().getMessage()))
			.securityMeasuresStatusOrder(assetGrid.getAssetMeasureStatusOrder())
			.riskAssessmentOptOutStatus(assetGrid.isThreatAssessmentOptOut()
				? "Fravalgt"
				: nullSafe(() -> assetGrid.getAssessment().getMessage()))
			.riskAssessmentOptOutStatusOrder(assetGrid.getRiskAssessmentOptOutStatusOrder())
			.dpiaStatus(assetGrid.isDpiaOptOut()
				? "Fravalgt"
				: nullSafe(() -> assetGrid.getDpiaScreeningConclusion().getMessage()))
			.dpiaStatusOrder(assetGrid.getDpiaStatusOrder())
			.tiaStatus(assetGrid.isTiaOptOut()
				? "Fravalgt"
				: nullSafe(() -> assetGrid.getTiaAssessment().getMessage()))
			.tiaStatusOrder(assetGrid.getTiaStatusOrder())
			.archive(nullSafe(() -> assetGrid.getArchive().getMessage()))
			.build();

		Set<AllowedAction> allowedActions = new HashSet<>();
		boolean isResponsible =	(assetGrid.getResponsibleUserNames() != null && assetGrid.getResponsibleUserUuids().contains(SecurityUtil.getPrincipalUuid()))
				|| (assetGrid.getManagerUuids() != null && assetGrid.getManagerUuids().contains(SecurityUtil.getPrincipalUuid()));
		if (SecurityUtil.isOperationAllowed(Roles.UPDATE_ALL)
				|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.UPDATE_OWNER_ONLY))) {
			allowedActions.add(AllowedAction.UPDATE);
		}
		if (SecurityUtil.isOperationAllowed(Roles.DELETE_ALL)
				|| (isResponsible && SecurityUtil.isOperationAllowed(Roles.DELETE_OWNER_ONLY))) {
			allowedActions.add(AllowedAction.DELETE);
		}

		assetDTO.setAllowedActions(allowedActions);
		return assetDTO;
    }

    default List<AssetDTO> toDTO(List<AssetGrid> assetGrids, Map<Long, Tag> tagsById) {
        List<AssetDTO> assetDTOS = new ArrayList<>();
        assetGrids.forEach(a -> assetDTOS.add(toDTO(a, tagsById)));
        return assetDTOS;
    }

    default BadgeDTO toBadge(final AiRiskFactor riskFactor) {
        return new BadgeDTO(riskFactor.name(), riskFactor.getMessage(), riskFactor.getBadgeClass());
    }

    default SupplierShallowEO toShallowEO(final AssetSupplierMapping mapping) {
        return SupplierShallowEO.builder()
            .id(mapping.getSupplier().getId())
            .name(mapping.getSupplier().getName())
            .build();
    }

    // embedded user references keep the shallow shape, positions/active are only exposed by the users API
    @Mappings({
        @Mapping(target = "active", ignore = true),
        @Mapping(target = "positions", ignore = true)
    })
    UserEO toEO(User user);

    @Mappings({
        @Mapping(source = "responsibleUsers", target = "systemOwners"),
        @Mapping(source = "managers", target = "responsibleUsers"),
        @Mapping(source = "departments", target = "departments"),
        @Mapping(source = "suppliers", target = "subSuppliers"),
        @Mapping(source = "assetType", target = "assetType"),
        @Mapping(source = "productLinks", target = "productLinks"),
		@Mapping(source = "assetCategory", target = "assetCategory", qualifiedByName = "assetCategoryApiName"),
		@Mapping(target = "maintainedFields", ignore = true),
		@Mapping(target = "lockedFields", ignore = true),
    })
    AssetEO toEO(Asset asset);


    List<AssetEO> toEO(List<Asset> asset);

    default PageEO<AssetEO> toEO(final Page<Asset> page) {
        return PageEO.<AssetEO>builder()
            .content(toEO(page.getContent()))
            .count(page.getNumberOfElements())
            .totalCount(page.getTotalElements())
            .totalPages(page.getTotalPages())
            .page(page.getNumber())
            .build();
    }


    default AssetTypeEO toEo(ChoiceValue choiceValue) {
        return AssetTypeEO.builder()
            .identifier(choiceValue.getIdentifier())
            .name(choiceValue.getCaption())
            .build();
    }

	@Named("assetCategoryApiName")
	default String assetCategoryApiName(final ChoiceValue category) {
		return category == null ? null : StandardAssetCategory.apiNameOf(category);
	}

	default List<String> map(List<AssetProductLink> links) {
		if (links == null) return null;
		return links.stream()
				.map(AssetProductLink::getUrl)
				.toList();
	}

	@Named("mapToProductLinks")
	default List<AssetProductLink> mapToProductLinks(List<String> urls) {
		if (urls == null) return null;
		return urls.stream()
				.map(url -> {
					AssetProductLink link = new AssetProductLink();
					link.setUrl(url);
					return link;
				})
				.toList();
	}


	@Mappings({
        @Mapping(target = "id", ignore = true),
        @Mapping(target = "entity", ignore = true)
    })
    Property fromEO(final PropertyEO property);

    Set<Property> fromEO(final Set<PropertyEO> property);

    List<Supplier> fromEO(final List<SupplierWriteEO> suppliers);

    default Supplier fromWriteEO(final SupplierWriteEO supplierWriteEO) {
        if (supplierWriteEO == null) {
            return null;
        }
        final Supplier supplier = new Supplier();
        supplier.setId(supplierWriteEO.getId());
        return supplier;
    }

    default User fromEO(final UserWriteEO eo) {
        return User.builder().uuid(eo.getUuid()).build();
    }

    @Mappings({
        @Mapping(target = "id", ignore = true),
        @Mapping(target = "version", ignore = true),
        @Mapping(target = "relationType", ignore = true),
        @Mapping(target = "createdAt", ignore = true),
        @Mapping(target = "createdBy", ignore = true),
        @Mapping(target = "updatedAt", ignore = true),
        @Mapping(target = "updatedBy", ignore = true),
        @Mapping(target = "dataProcessing", ignore = true),
        @Mapping(target = "tia", ignore = true),
        @Mapping(target = "assetOversights", ignore = true),
        @Mapping(target = "responsibleUsers", source = "systemOwners"),
        @Mapping(target = "operationResponsibleUsers", ignore = true),
        @Mapping(target = "suppliers", ignore = true),
        @Mapping(target = "measures", ignore = true),
        @Mapping(target = "dpias", ignore = true),
        @Mapping(target = "managers", source = "responsibleUsers"),
        @Mapping(target = "deleted", ignore = true),
        @Mapping(target = "localizedEnums", ignore = true),
        @Mapping(target = "threatAssessmentOptOut", ignore = true),
        @Mapping(target = "threatAssessmentOptOutReason", ignore = true),
        @Mapping(target = "tiaOptOut", ignore = true),
        @Mapping(target = "tiaOptOutReason", ignore = true),
        @Mapping(target = "dpiaOptOut", ignore = true),
        @Mapping(target = "dpiaOptOutReason", ignore = true),
        @Mapping(target = "oversightResponsibleUser", ignore = true),
        @Mapping(target = "assetType", ignore = true),
		@Mapping(target = "assetCategory", ignore = true),
		@Mapping(target = "aiStatus", source = "aiStatus", defaultValue = "UNDECIDED"),
		@Mapping(target = "active", ignore = true),
		@Mapping(target = "dpiaCompletionStatus", ignore = true),
		@Mapping(target = "threatAssessmentCompletionStatus", ignore = true),
		@Mapping(target = "tags", ignore = true),
		@Mapping(source = "productLinks", target = "productLinks", qualifiedByName = "mapToProductLinks"),
		@Mapping(target = "departments", source = "departments"),
		@Mapping(target = "assetMeasureStatus", ignore = true),
		@Mapping(target = "additionalSupervisoryModels", ignore = true)
	})
    Asset fromEO(AssetCreateEO assetCreateEO);

}
