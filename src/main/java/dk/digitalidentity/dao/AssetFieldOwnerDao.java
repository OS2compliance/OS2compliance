package dk.digitalidentity.dao;

import dk.digitalidentity.model.entity.AssetFieldOwner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssetFieldOwnerDao extends JpaRepository<AssetFieldOwner, Long> {
	List<AssetFieldOwner> findByAssetId(Long assetId);
}
