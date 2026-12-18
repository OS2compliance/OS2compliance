package dk.digitalidentity.controller.rest.Admin;

import dk.digitalidentity.security.annotations.sections.RequireTask;
import dk.digitalidentity.exception.ChoiceValueException;
import dk.digitalidentity.model.ExcelColumn;
import dk.digitalidentity.model.ExcludeFromExport;
import dk.digitalidentity.model.dto.excel.ExcelExportRequest;
import dk.digitalidentity.model.dto.excel.ExportMetadataDTO;
import dk.digitalidentity.model.entity.ChoiceList;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.security.annotations.crud.RequireCreateAll;
import dk.digitalidentity.security.annotations.crud.RequireReadOwnerOnly;
import dk.digitalidentity.security.annotations.crud.RequireUpdateAll;
import dk.digitalidentity.security.annotations.sections.RequireAdmin;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.ChoiceValueService;
import dk.digitalidentity.service.ExcelExportHelperService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@Slf4j
@RestController
@RequireAdmin
@RequiredArgsConstructor
@RequestMapping(value = "rest/choicelists/custom", consumes = "application/json", produces = "application/json")
public class CustomChoiceListRestController {

    private final ChoiceService choiceService;
	private final ChoiceValueService choiceValueService;
	private final ExcelExportHelperService excelExportHelperService;

	// Request/Response DTOs
	public record CreateChoiceListRecord(String caption, String description) {}
	public record ChoiceValueResponse(boolean success, Long choiceListId, String error) {
		public static ChoiceValueResponse success(Long choiceListId) {
			return new ChoiceValueResponse(true, choiceListId, null);
		}

		public static ChoiceValueResponse error(String error) {
			return new ChoiceValueResponse(false, null, error);
		}
	}

	public record ChoiceValueDetailResponse(boolean success, Long id, String caption, String description, String identifier, String error) {
		public static ChoiceValueDetailResponse success(ChoiceValue choiceValue) {
			return new ChoiceValueDetailResponse(
					true,
					choiceValue.getId(),
					choiceValue.getCaption(),
					choiceValue.getDescription() != null ? choiceValue.getDescription() : "",
					choiceValue.getIdentifier(),
					null
			);
		}

		public static ChoiceValueDetailResponse error(String error) {
			return new ChoiceValueDetailResponse(false, null, null, null, null, error);
		}
	}

	@RequireCreateAll
	@PostMapping("/{choiceListId}/create")
	public ResponseEntity<ChoiceValueResponse> createChoiceValue(
			@PathVariable Long choiceListId,
			@RequestBody CreateChoiceListRecord createChoiceListRecord) {

		ChoiceList choiceList = choiceService.findChoiceList(choiceListId).orElse(null);
		if (choiceList == null) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error("Could not find choiceList"));
		}

		// Generate unique identifier using timestamp; no commas, as sets of identifiers are stored comma separated
		long timestamp = System.currentTimeMillis();
		String identifier = choiceList.getIdentifier() + "-" + createChoiceListRecord.caption().replace(",", "") + "-" + timestamp;

		try {
			choiceService.createValue(choiceList, identifier, createChoiceListRecord.caption(), createChoiceListRecord.description());
		} catch (final ChoiceValueException e) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error(message(e)));
		}

		return ResponseEntity.ok(ChoiceValueResponse.success(choiceListId));
	}

	@RequireUpdateAll
	@PostMapping("/{choiceListId}/{choiceValueId}/edit")
	public ResponseEntity<ChoiceValueResponse> editChoiceValue(
			@PathVariable Long choiceListId,
			@PathVariable Long choiceValueId,
			@RequestBody CreateChoiceListRecord updateRecord) {

		ChoiceList choiceList = choiceService.findChoiceList(choiceListId).orElse(null);
		if (choiceList == null) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error("Could not find choiceList"));
		}
		ChoiceValue choiceValue = choiceService.findValueInList(choiceList, choiceValueId).orElse(null);
		if (choiceValue == null) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error("Could not find choice value"));
		}

		try {
			choiceService.updateValue(choiceList, choiceValue, updateRecord.caption(), updateRecord.description());
		} catch (final ChoiceValueException e) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error(message(e)));
		}

		return ResponseEntity.ok(ChoiceValueResponse.success(choiceListId));
	}

	@RequireUpdateAll
	@PostMapping("/{choiceListId}/{choiceValueId}/delete")
	public ResponseEntity<ChoiceValueResponse> deleteChoiceValue(
			@PathVariable Long choiceListId,
			@PathVariable Long choiceValueId) {

		ChoiceList choiceList = choiceService.findChoiceList(choiceListId).orElse(null);
		if (choiceList == null) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error("Could not find choiceList"));
		}
		ChoiceValue choiceValue = choiceService.findValueInList(choiceList, choiceValueId).orElse(null);
		if (choiceValue == null) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error("Could not find choice value"));
		}

		try {
			choiceService.deleteValue(choiceList, choiceValue);
		} catch (final ChoiceValueException e) {
			return ResponseEntity.badRequest().body(ChoiceValueResponse.error(message(e)));
		}

		return ResponseEntity.ok(ChoiceValueResponse.success(choiceListId));
	}

	private static String message(final ChoiceValueException e) {
		return switch (e.getReason()) {
			case LIST_NOT_CUSTOMIZABLE -> "Listen kan ikke tilpasses";
			case VALUE_NOT_EDITABLE -> "Værdien kommer med OS2compliance og kan ikke slettes";
			case DUPLICATE_IDENTIFIER -> "Der findes allerede en værdi med samme identifier";
			case IN_USE -> "Værdien er i brug og kan ikke slettes";
		};
	}
	
	// Used by the task description templates, so it belongs to the task module and not to the admin pages
	@RequireTask
	@RequireReadOwnerOnly
	@GetMapping(value = "/choiceValue/{choiceValueId}", consumes = "*/*")
	public ResponseEntity<ChoiceValueDetailResponse> getChoiceValue(@PathVariable Long choiceValueId) {

		ChoiceValue choiceValue = choiceValueService.findById(choiceValueId).orElse(null);
		if (choiceValue == null) {
			return ResponseEntity.badRequest().body(ChoiceValueDetailResponse.error("Could not find choice value"));
		}

		return ResponseEntity.ok(ChoiceValueDetailResponse.success(choiceValue));
	}

	record ChoiceListExportDTO(
			@ExcludeFromExport
			Long id,
			@ExcelColumn(headerName = "Titel", order = 1)
			String name
	) {}

	@GetMapping(value = "export-metadata", consumes = "*/*")
	@RequireReadOwnerOnly
	public ExportMetadataDTO getExportMetadata() {
		return excelExportHelperService.getMetadata(ChoiceListExportDTO.class);
	}

	@PostMapping("export-custom")
	@RequireReadOwnerOnly
	public void exportCustom(
			@RequestBody ExcelExportRequest request,
			HttpServletResponse response
	) throws IOException {
		List<Long> ids = request.getSelectedIds().stream()
				.map(Long::parseLong)
				.toList();

		List<ChoiceList> choiceLists = choiceService.findByIds(ids);

		if (choiceLists.isEmpty()) {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			return;
		}

		List<ChoiceListExportDTO> dtos = choiceLists.stream()
				.map(cl -> new ChoiceListExportDTO(
						cl.getId(),
						cl.getName()
				))
				.toList();

		excelExportHelperService.exportEntities(
				ChoiceListExportDTO.class,
				dtos,
				request,
				response
		);
	}
}
