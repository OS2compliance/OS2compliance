package dk.digitalidentity.model.entity;

import dk.digitalidentity.model.entity.enums.OwnableAssetField;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "asset_field_owners")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssetFieldOwner {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "asset_id", nullable = false)
	private Long assetId;

	@Column(nullable = false)
	@Enumerated(EnumType.STRING)
	private OwnableAssetField field;

	@ManyToOne(optional = false, fetch = FetchType.LAZY)
	@JoinColumn(name = "api_client_id")
	private ApiClient apiClient;
}
