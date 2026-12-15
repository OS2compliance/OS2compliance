package dk.digitalidentity.dao;

import dk.digitalidentity.model.entity.AssetFieldOwner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AssetFieldOwnerDao extends JpaRepository<AssetFieldOwner, Long> {
	@Query("select o from AssetFieldOwner o join fetch o.apiClient where o.assetId in :assetIds")
	List<AssetFieldOwner> findByAssetIdIn(@Param("assetIds") Collection<Long> assetIds);
}
