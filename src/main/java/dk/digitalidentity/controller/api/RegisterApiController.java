package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.RegisterApiMapper;
import dk.digitalidentity.model.api.ChoiceValueEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.api.OrganisationUnitEO;
import dk.digitalidentity.model.api.PageEO;
import dk.digitalidentity.model.api.RegisterCreateEO;
import dk.digitalidentity.model.api.RegisterEO;
import dk.digitalidentity.model.api.RegisterUpdateEO;
import dk.digitalidentity.model.api.UserWriteEO;
import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.model.entity.OrganisationUnit;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.Task;
import dk.digitalidentity.model.entity.User;
import dk.digitalidentity.model.entity.enums.Criticality;
import dk.digitalidentity.model.entity.enums.InformationObligationStatus;
import dk.digitalidentity.model.entity.enums.TaskType;
import dk.digitalidentity.model.entity.kle.KLEGroup;
import dk.digitalidentity.model.entity.kle.KLELegalReference;
import dk.digitalidentity.model.entity.kle.KLEMainGroup;
import dk.digitalidentity.model.entity.kle.KLESubject;
import dk.digitalidentity.service.ChoiceService;
import dk.digitalidentity.service.OrganisationService;
import dk.digitalidentity.service.RegisterService;
import dk.digitalidentity.service.TaskService;
import dk.digitalidentity.service.UserService;
import dk.digitalidentity.service.kle.KLEGroupService;
import dk.digitalidentity.service.kle.KLELegalReferenceService;
import dk.digitalidentity.service.kle.KLEMainGroupService;
import dk.digitalidentity.service.kle.KLESubjectService;
import dk.digitalidentity.service.tag.TagService;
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
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.ASSET_ASSESSMENT_PROPERTY;
import static dk.digitalidentity.Constants.CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID;

@RestController
@RequestMapping(value = "/api/v1/registers")
@Tag(name = "Registers resource")
@RequiredArgsConstructor
public class RegisterApiController {
	private static final String STATUS_LIST = "register-status";
	private static final String REGARDING_LIST = "record-of-processing-activity-regarding";
	private static final String[] GDPR_LISTS = {"register-gdpr", "register-gdpr-p6", "register-gdpr-p7"};
	// Written by OS2compliance itself, so clients can neither set nor remove it
	private static final Set<String> MANAGED_PROPERTY_KEYS = Set.of(ASSET_ASSESSMENT_PROPERTY);

	private final RegisterService registerService;
	private final RegisterApiMapper registerMapper;
	private final UserService userService;
	private final OrganisationService organisationService;
	private final TagService tagService;
	private final ChoiceService choiceService;
	private final TaskService taskService;
	private final KLEMainGroupService kleMainGroupService;
	private final KLEGroupService kleGroupService;
	private final KLESubjectService kleSubjectService;
	private final KLELegalReferenceService kleLegalReferenceService;
	private final ApiChoiceValues choiceValues;
	private final EntityManager entityManager;

	@Operation(summary = "Fetch a register")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "Get a register"),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(value = "{id}", produces = "application/json")
	public RegisterEO read(@PathVariable final Long id) {
		return registerMapper.toEO(findRegister(id));
	}

	@Operation(summary = "List all registers", description = "The result is ordered by id. Data processing and consequence assessment are separate resources under /registers/{id}.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "All registers"),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public PageEO<RegisterEO> list(@Parameter(description = "Page size to fetch, max is 500") @RequestParam(value = "pageSize", defaultValue = "100") @Max(500) final int pageSize,
			@Parameter(description = "The page to fetch, first page is 0") @RequestParam(value = "page", defaultValue = "0") @PositiveOrZero final int page) {
		return registerMapper.toEO(registerService.getPaged(pageSize, page));
	}

	@Operation(summary = "Create a register", description = "The register gets the status not started unless a status is sent. An empty data processing and consequence assessment are created along with it.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "201", description = "The created register"),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PostMapping(produces = "application/json", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.CREATED)
	public RegisterEO create(@Valid @RequestBody final RegisterCreateEO registerCreateEO) {
		final Register register = new Register();
		apply(registerCreateEO, register);
		final Register saved = registerService.save(register);
		// Saving also touches the register after it was inserted, so its version has to settle before it is returned
		entityManager.flush();
		entityManager.refresh(saved);
		return registerMapper.toEO(saved);
	}

	@Operation(summary = "Update a register", description = "Updates a register, the client should make a GET request first to ensure they have the newest version, update the fields they need and then call this method with the complete entity. Fields and lists that are left out are cleared, except the status which is kept. <br><u>NOTICE! properties are used by multiple parties so make sure to never remove unknown properties, and prefix your properties so they are unique. The property asset_assessment is managed by OS2compliance, it is kept and cannot be set</u>")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "409", description = "Conflicting version", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(value = "{id}", consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final RegisterUpdateEO registerUpdateEO) {
		final Register register = findRegister(id);
		if (register.getVersion() != registerUpdateEO.getVersion()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Version mismatch");
		}
		apply(registerUpdateEO, register);
		registerService.save(register);
	}

	@Operation(summary = "Delete a register", description = "Deletes the register, its data processing, its consequence assessment and the controls related to it")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@DeleteMapping(value = "{id}")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable final Long id) {
		final Register register = findRegister(id);
		// The related controls are deleted along with the register, as in the user interface
		final List<Task> controls = taskService.findRelatedTasks(register, task -> task.getTaskType() == TaskType.CHECK);
		taskService.deleteAll(controls);
		registerService.delete(register);
	}

	private Register findRegister(final Long id) {
		return registerService.findNotDeleted(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Register not found"));
	}
	private void apply(final RegisterCreateEO eo, final Register register) {
		register.setName(eo.getName());
		register.setDescription(eo.getDescription());
		register.setCriticality(eo.getCriticality() == null ? null : Criticality.valueOf(eo.getCriticality().name()));
		applyStatus(eo.getStatus(), register);
		register.setResponsibleUsers(findUsers(eo.getResponsibleUsers()));
		register.setCustomResponsibleUsers(findUsers(eo.getCustomResponsibleUsers()));
		register.setResponsibleOus(findOrganisationUnits(eo.getResponsibleOus(), "Responsible organisation unit not found"));
		register.setDepartments(findOrganisationUnits(eo.getDepartments(), "Department not found"));
		register.setRegisterRegarding(findChoiceValues(REGARDING_LIST, eo.getRegisterRegarding(), "Register regarding identifier is not valid"));
		register.setInformationResponsible(eo.getInformationResponsible());
		register.setEmergencyPlanLink(eo.getEmergencyPlanLink());
		register.setSecurityPrecautions(eo.getSecurityPrecautions());

		register.setPurpose(eo.getPurpose());
		register.setPurposeNotes(eo.getPurposeNotes());
		choiceValues.requireIdentifiers(eo.getGdprChoices(), "GDPR choice identifier is not valid", GDPR_LISTS);
		register.setGdprChoices(eo.getGdprChoices() == null ? new HashSet<>() : new HashSet<>(eo.getGdprChoices()));
		register.setConsent(eo.getConsent());
		register.setInformationObligation(eo.getInformationObligation() == null ? null : InformationObligationStatus.valueOf(eo.getInformationObligation().name()));
		register.setInformationObligationDesc(eo.getInformationObligationDesc());
		register.setSupplementalLegalBasis(eo.getSupplementalLegalBasis());
		register.setOtherLegalReferences(eo.getOtherLegalReferences());
		register.setRelevantKLELegalReferences(requireAll(eo.getRelevantLegalReferences(), legalReferences(eo.getRelevantLegalReferences()), "KLE legal reference not found"));
		register.setKleMainGroups(requireAll(eo.getKleMainGroups(), mainGroups(eo.getKleMainGroups()), "KLE main group not found"));
		register.setKleGroups(requireAll(eo.getKleGroups(), groups(eo.getKleGroups()), "KLE group not found"));
		register.setKleSubjects(requireAll(eo.getKleSubjects(), subjects(eo.getKleSubjects()), "KLE subject not found"));

		register.getTags().clear();
		if (eo.getTags() != null) {
			eo.getTags().forEach(tag -> register.getTags().add(tagService.findById(tag.getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag not found"))));
		}
		ApiProperties.replace(register, eo.getProperties(), MANAGED_PROPERTY_KEYS);
	}

	private void applyStatus(final ChoiceValueEO status, final Register register) {
		if (status != null) {
			register.setStatus(choiceValues.find(STATUS_LIST, status.getIdentifier(), "Status identifier is not valid"));
		} else if (register.getStatus() == null) {
			register.setStatus(choiceService.getValue(CHOICE_LIST_REGISTER_STATUS_NOT_STARTED_ID)
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Default register status not found")));
		}
	}

	private List<User> findUsers(final List<UserWriteEO> users) {
		if (users == null) {
			return new ArrayList<>();
		}
		return users.stream()
				.map(user -> Optional.ofNullable(user.getUuid())
						.flatMap(userService::findByUuid)
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responsible user not found")))
				.distinct()
				.collect(Collectors.toCollection(ArrayList::new));
	}

	private List<OrganisationUnit> findOrganisationUnits(final List<OrganisationUnitEO> organisationUnits, final String notFoundMessage) {
		if (organisationUnits == null) {
			return new ArrayList<>();
		}
		return organisationUnits.stream()
				.map(unit -> Optional.ofNullable(unit.getUuid())
						.filter(StringUtils::hasText)
						.flatMap(organisationService::findByUuid)
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, notFoundMessage)))
				.distinct()
				.collect(Collectors.toCollection(ArrayList::new));
	}

	private Set<ChoiceValue> findChoiceValues(final String listIdentifier, final List<ChoiceValueEO> values, final String notFoundMessage) {
		final Set<ChoiceValue> result = new LinkedHashSet<>();
		if (values != null) {
			values.forEach(value -> result.add(choiceValues.find(listIdentifier, value.getIdentifier(), notFoundMessage)));
		}
		return result;
	}

	private Set<KLEMainGroup> mainGroups(final Set<String> numbers) {
		return numbers == null || numbers.isEmpty() ? Set.of() : kleMainGroupService.getAllByMainGroupNumbers(numbers);
	}

	private Set<KLEGroup> groups(final Set<String> numbers) {
		return numbers == null || numbers.isEmpty() ? Set.of() : kleGroupService.getAllByGroupNumbers(numbers);
	}

	private Set<KLESubject> subjects(final Set<String> numbers) {
		return numbers == null || numbers.isEmpty() ? Set.of() : kleSubjectService.findAllBySubjectNumbers(numbers);
	}

	private Set<KLELegalReference> legalReferences(final Set<String> accessionNumbers) {
		return accessionNumbers == null || accessionNumbers.isEmpty() ? Set.of() : kleLegalReferenceService.getAllWithAccessionNumberIn(accessionNumbers);
	}

	// The KLE services silently skip unknown numbers, so a smaller result means a number did not exist
	private static <T> Set<T> requireAll(final Set<String> requested, final Set<T> found, final String notFoundMessage) {
		if (requested != null && found.size() != requested.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, notFoundMessage);
		}
		return new HashSet<>(found);
	}
}
