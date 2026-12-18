package dk.digitalidentity.controller.api;

import dk.digitalidentity.dao.ContactDao;
import dk.digitalidentity.mapping.ContactApiMapper;
import dk.digitalidentity.model.api.ContactCreateEO;
import dk.digitalidentity.model.api.ContactEO;
import dk.digitalidentity.model.api.ContactUpdateEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.entity.Contact;
import dk.digitalidentity.service.RelationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/contacts")
@Tag(name = "Contacts resource")
@RequiredArgsConstructor
public class ContactApiController {
	private final ContactDao contactDao;
	private final ContactApiMapper contactMapper;
	private final RelationService relationService;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch a contact person")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a contact person"),
			@ApiResponse(responseCode = "404", description = "Contact person not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public ContactEO read(@PathVariable final Long id) {
		return contactMapper.toEO(findContact(id));
	}

	@Operation(summary = "List all contact persons", description = "The result is ordered by id")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All contact persons"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<ContactEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		return contactMapper.toEO(contactDao.findAll(PageRequest.of(page, pageSize, Sort.by("id"))));
	}

	@Operation(summary = "Create a contact person", description = "The contact person is created on its own. It is not related to anything until it is related to a supplier or something else.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created contact person"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public ContactEO create(@Valid @RequestBody final ContactCreateEO contactCreateEO) {
		final Contact contact = new Contact();
		apply(contactCreateEO, contact);
		final Contact saved = contactDao.saveAndFlush(contact);
		// The row can be updated once more right after it is inserted, so its version has to settle before it is returned
		entityManager.flush();
		entityManager.refresh(saved);
		return contactMapper.toEO(saved);
	}

	@Operation(summary = "Update a contact person", description = "Updates a contact person, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Fields that are left out are cleared. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Contact person not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final ContactUpdateEO contactUpdateEO) {
		final Contact contact = findContact(id);
		if (contact.getVersion() != contactUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		apply(contactUpdateEO, contact);
		contactDao.save(contact);
	}

	@Operation(summary = "Delete a contact person", description = "Deletes the contact person and its relations")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Contact person not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		final Contact contact = findContact(id);
		relationService.deleteRelatedTo(contact.getId());
		contactDao.delete(contact);
	}

	private Contact findContact(final Long id) {
		return contactDao.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact person not found"));
	}

	private void apply(final ContactCreateEO eo, final Contact contact) {
		contact.setName(eo.getName());
		contact.setRole(eo.getRole());
		contact.setPhone(eo.getPhone());
		contact.setMail(eo.getMail());
		ApiProperties.replace(contact, eo.getProperties(), Set.of());
	}
}
