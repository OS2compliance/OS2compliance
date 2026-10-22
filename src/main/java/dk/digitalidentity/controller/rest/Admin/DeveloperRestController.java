package dk.digitalidentity.controller.rest.Admin;

import dk.digitalidentity.security.annotations.sections.RequireAdmin;
import dk.digitalidentity.service.ErDiagramService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequireAdmin
@RequestMapping("rest/admin/developer/datamodel")
@RequiredArgsConstructor
public class DeveloperRestController {
	private final ErDiagramService erDiagramService;

	@GetMapping(value = "entities", produces = "application/json")
	public List<String> entities() {
		return erDiagramService.tableNames();
	}

	@GetMapping(value = "er-diagram", produces = "text/plain;charset=UTF-8")
	public ResponseEntity<String> erDiagram(@RequestParam(value = "entity", required = false) final String entity,
			@RequestParam(value = "depth", defaultValue = "1") final int depth,
			@RequestParam(value = "columns", defaultValue = "true") final boolean columns,
			@RequestParam(value = "download", defaultValue = "false") final boolean download) {
		final String diagram = erDiagramService.renderMermaid(entity, depth, columns)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Entity not found"));
		final ResponseEntity.BodyBuilder response = ResponseEntity.ok();
		if (download) {
			response.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("os2compliance-er-diagram.mmd").build().toString());
		}
		return response.body(diagram);
	}
}
