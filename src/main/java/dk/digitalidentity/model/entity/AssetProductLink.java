package dk.digitalidentity.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "assets_product_links")
@Getter
@Setter
@NoArgsConstructor
public class AssetProductLink extends AbstractLink {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@JsonIgnore
	@ManyToOne
	@JoinColumn(name = "asset_id", nullable = false)
	private Asset asset;

	public AssetProductLink(final Long id, final String url, final String name, final Asset asset) {
		this.id = id;
		setUrl(url);
		setName(name);
		this.asset = asset;
	}

	public AssetProductLink(final Long id, final String url, final Asset asset) {
		this(id, url, null, asset);
	}
}
