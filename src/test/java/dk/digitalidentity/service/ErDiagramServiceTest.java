package dk.digitalidentity.service;

import dk.digitalidentity.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ErDiagramServiceTest extends BaseIntegrationTest {

	@Autowired
	private ErDiagramService erDiagramService;

	@Test
	public void fullDiagramContainsBusinessTablesOnly() {
		final String diagram = erDiagramService.renderMermaid(null, 0, false).orElseThrow();

		assertTrue(diagram.startsWith("erDiagram"));
		assertTrue(diagram.contains("    tasks\n"));
		assertTrue(diagram.contains("    assets\n"));
		assertFalse(diagram.contains("view_gridjs_tasks"));
		assertFalse(diagram.contains("_aud"));
	}

	@Test
	public void focusedDiagramShowsColumnsAndRelations() {
		final String diagram = erDiagramService.renderMermaid("Task", 1, true).orElseThrow();

		assertTrue(diagram.contains("    tasks {\n"));
		assertTrue(diagram.contains(" PK"));
		assertTrue(diagram.contains("}o--") || diagram.contains("||--") || diagram.contains("|o--"));
	}

	@Test
	public void unknownFocusGivesEmptyResult() {
		assertTrue(erDiagramService.renderMermaid("does-not-exist", 1, true).isEmpty());
	}
}
