package dk.digitalidentity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dk.digitalidentity.model.dto.AssetDTO;
import dk.digitalidentity.model.dto.excel.ColumnInfo;
import dk.digitalidentity.model.dto.excel.ExcelExportRequest;
import jakarta.servlet.http.HttpServletResponse;

class ExcelExportHelperServiceFieldVisibilityTest {
	private ExcelExportService excelExportService;
	private ExcelExportHelperService helper;

	@BeforeEach
	void setUp() {
		excelExportService = mock(ExcelExportService.class);
		final FieldVisibilityService fieldVisibilityService = mock(FieldVisibilityService.class);
		when(fieldVisibilityService.getHiddenExcelFields(any(Class.class))).thenReturn(Set.of());
		when(fieldVisibilityService.getHiddenExcelFields(AssetDTO.class)).thenReturn(Set.of("description"));
		helper = new ExcelExportHelperService(excelExportService, fieldVisibilityService);
	}

	@Test
	void hiddenFieldIsNotOfferedAsColumn() {
		final List<String> columns = helper.getAvailableColumnsFromDTO(AssetDTO.class).stream().map(ColumnInfo::getFieldName).toList();

		assertThat(columns).contains("name", "contractDate").doesNotContain("description");
	}

	@Test
	void hiddenFieldIsDroppedFromAPostedSelection() throws Exception {
		final ExcelExportRequest request = new ExcelExportRequest();
		request.setSelectedColumns(List.of("name", "description", "contractDate"));
		request.setFileName("Aktiver");
		final AssetDTO dto = new AssetDTO();

		helper.exportEntities(AssetDTO.class, List.of(dto), request, mock(HttpServletResponse.class));

		verify(excelExportService).exportToExcelWithColumns(eq(List.of(dto)), eq(AssetDTO.class),
				eq(List.of("name", "contractDate")), eq("Aktiver"), any());
	}
}
