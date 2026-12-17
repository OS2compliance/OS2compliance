package dk.digitalidentity.model.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

public class AssetTest {

	@Test
	public void replaceProductLinksKeepsNameOfRemainingUrl() {
		final Asset asset = new Asset();
		asset.getProductLinks().add(new AssetProductLink(null, "https://bevares.dk", "Vejledning", asset));
		asset.getProductLinks().add(new AssetProductLink(null, "https://fjernes.dk", "Fjernes", asset));

		asset.replaceProductLinks(List.of("bevares.dk", "https://ny.dk"));

		assertThat(asset.getProductLinks())
				.extracting(AssetProductLink::getUrl, AssetProductLink::getName)
				.containsExactly(tuple("https://bevares.dk", "Vejledning"), tuple("https://ny.dk", null));
	}

	@Test
	public void replaceProductLinksSkipsBlankUrl() {
		final Asset asset = new Asset();

		asset.replaceProductLinks(List.of(" ", "https://ny.dk"));

		assertThat(asset.getProductLinks()).extracting(AssetProductLink::getUrl).containsExactly("https://ny.dk");
	}
}
