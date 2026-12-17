package dk.digitalidentity.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dk.digitalidentity.service.tag.TagableRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import dk.digitalidentity.model.entity.Asset;
import dk.digitalidentity.model.entity.Supplier;

public interface AssetDao extends TagableRepository<Asset> {

    @Query("select a from Asset a inner join Property p on p.entity=a where p.key=:key and p.value=:value")
    Optional<Asset> findByPropertyValue(@Param("key") final String key, @Param("value") final String value);

    @Query("select a from Asset a inner join Property p on p.entity=a where p.key=:key")
    List<Asset> findWithPropertyKey(@Param("key") final String key);

	@Query("select a from Asset a where a.supplier.id = :supplierId and a.deleted = false")
	List<Asset> findBySupplierId(@Param("supplierId") Long supplierId);

    List<Asset> findAllByIdInAndDeletedFalse(Collection<Long> ids);

    Optional<Asset> findByIdAndDeletedFalse(final Long id);

    List<Asset> findByActiveFalseAndDeletedFalse();

    List<Asset> findBySupplierAndDeletedFalse(final Supplier supplier);

    @Query("select a from Asset a where a.name like :search and a.deleted=false")
    Page<Asset> searchForAsset(@Param("search") final String search, final Pageable pageable);

    List<Asset> findByDeletedFalse(Sort sort);

	// ordered, since the joins may otherwise change which rows land on a page
	@EntityGraph(type = EntityGraph.EntityGraphType.LOAD, attributePaths = {"assetType", "assetCategory", "supervisoryModel", "supplier", "oversightResponsibleUser", "dataProcessing", "tia"})
	@Query("select a from Asset a where a.deleted = false order by a.id")
	Page<Asset> findNonDeletedAssets(Pageable pageable);

	// one collection per query, as Hibernate refuses to fetch several lists at once
	@Query("select a from Asset a left join fetch a.responsibleUsers where a in :assets")
	List<Asset> fetchResponsibleUsers(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.managers where a in :assets")
	List<Asset> fetchManagers(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.operationResponsibleUsers where a in :assets")
	List<Asset> fetchOperationResponsibleUsers(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.departments where a in :assets")
	List<Asset> fetchDepartments(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.suppliers s left join fetch s.supplier where a in :assets")
	List<Asset> fetchSubSuppliers(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.productLinks where a in :assets")
	List<Asset> fetchProductLinks(@Param("assets") Collection<Asset> assets);

	@Query("select a from Asset a left join fetch a.properties where a in :assets")
	List<Asset> fetchProperties(@Param("assets") Collection<Asset> assets);

    long countByAssetType_Id(Long id);

	boolean existsByResponsibleUsers_UuidContains(String userUuid);

	Set<Asset> findByResponsibleUsers_Uuid(String uuid);

	List<Asset> findAllById(Long id);

	boolean existsBySupervisoryModelId(Long supervisoryModelId);

	boolean existsByAssetCategoryId(Long assetCategoryId);

	@Query("select count(a) from Asset a where a.supplier.id = :supplierId and a.deleted = false")
	long countBySupplierId(@Param("supplierId") Long supplierId);

	List<Asset> findAllByAssetType_Identifier(String identifier);

	Set<Asset> findByAssetType_IdentifierAndResponsibleUsers_Uuid(String identifier, String userUuid);
}
