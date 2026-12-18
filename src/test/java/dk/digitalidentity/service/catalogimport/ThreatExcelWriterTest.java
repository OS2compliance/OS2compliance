package dk.digitalidentity.service.catalogimport;

import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ThreatExcelWriterTest {
	private final ThreatExcelWriter writer = new ThreatExcelWriter();
	private final XlsxThreatImportReader reader = new XlsxThreatImportReader();

	@Test
	void exportedThreatsCanBeReadBackByTheImportReader() {
		final List<ThreatCatalogThreat> threats = List.of(
				threat("Teknisk", "Æble, øl og åben dør"),
				threat("Teknisk", "Med \"citationstegn\"; semikolon og\nlinjeskift"),
				threat("Organisatorisk", "=SUM(1+1)")
		);

		assertThat(reader.read(writer.write(threats))).containsExactly(
				new ThreatImportRow(2, "Teknisk", "Æble, øl og åben dør"),
				new ThreatImportRow(3, "Teknisk", "Med \"citationstegn\"; semikolon og\nlinjeskift"),
				new ThreatImportRow(4, "Organisatorisk", "=SUM(1+1)")
		);
	}

	@Test
	void templateHasNoThreatRows() {
		assertThat(reader.read(writer.writeTemplate())).isEmpty();
	}

	@Test
	void cutsDescriptionsThatExceedTheExcelCellLimit() {
		final byte[] content = writer.write(List.of(threat("Teknisk", "y".repeat(40_000))));

		assertThat(reader.read(content).get(0).description()).hasSize(32_767);
	}

	private static ThreatCatalogThreat threat(final String type, final String description) {
		final ThreatCatalogThreat threat = new ThreatCatalogThreat();
		threat.setThreatType(type);
		threat.setDescription(description);
		return threat;
	}
}
