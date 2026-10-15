package dk.digitalidentity.controller.api;

import dk.digitalidentity.mapping.DataProcessingApiMapper;
import dk.digitalidentity.model.api.DataProcessingCategoryEO;
import dk.digitalidentity.model.api.DataProcessingEO;
import dk.digitalidentity.model.api.DataProcessingReceiverEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.dto.DataProcessingCategoriesRegisteredDTO;
import dk.digitalidentity.model.dto.DataProcessingDTO;
import dk.digitalidentity.model.dto.DataProcessingInformationReceiverDTO;
import dk.digitalidentity.model.entity.DataProcessing;
import dk.digitalidentity.model.entity.Register;
import dk.digitalidentity.model.entity.data_processing.enums.ReceiverLocation;
import dk.digitalidentity.model.entity.enums.DeletionProcedure;
import dk.digitalidentity.model.entity.enums.InformationPassedOn;
import dk.digitalidentity.model.entity.enums.LoggingProcedure;
import dk.digitalidentity.model.entity.enums.UserManagementProcedure;
import dk.digitalidentity.service.DataProcessingService;
import dk.digitalidentity.service.RegisterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping(value = "/api/v1/registers/{id}/data-processing")
@Tag(name = "Register data processing resource")
@RequiredArgsConstructor
public class RegisterDataProcessingApiController {
	private static final String ACCESS_WHO_LIST = "dp-access-who-list";
	private static final String ACCESS_COUNT_LIST = "dp-access-count-list";
	private static final String PERSON_COUNT_LIST = "dp-count-processing-list";
	private static final String STORAGE_TIME_LIST = "dp-person-storage-duration-list";
	private static final String CATEGORIES_LIST = "dp-categories-list";
	private static final String PERSON_INFORMATION_LIST = "dp-person-categories-list";
	private static final String SENSITIVE_PERSON_INFORMATION_LIST = "dp-person-categories-sensitive-list";
	private static final String RECEIVER_LIST = "dp-receiver-list";

	private final RegisterService registerService;
	private final DataProcessingService dataProcessingService;
	private final DataProcessingApiMapper dataProcessingMapper;
	private final ApiChoiceValues choiceValues;

	@Operation(summary = "Fetch the data processing of a register")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "200", description = "The data processing"),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@GetMapping(produces = "application/json")
	public DataProcessingEO read(@PathVariable final Long id) {
		final DataProcessing dataProcessing = Optional.ofNullable(findRegister(id).getDataProcessing()).orElseGet(DataProcessing::new);
		return dataProcessingMapper.toEO(dataProcessing);
	}

	@Operation(summary = "Update the data processing of a register", description = "Replaces the data processing, so fields and lists that are left out are cleared. The data processing is created together with the register, so there is nothing to create or delete. It has no version, so the last update wins.")
	@ApiResponses(value = {
			@ApiResponse(responseCode = "204", description = "No content", content = @Content(mediaType = "application/json", schema = @Schema())),
			@ApiResponse(responseCode = "400", description = "Invalid request", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "404", description = "Register not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class))),
			@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorEO.class)))
	})
	@PutMapping(consumes = "application/json")
	@Transactional
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void update(@PathVariable final Long id, @Valid @RequestBody final DataProcessingEO dataProcessingEO) {
		final Register register = findRegister(id);
		validate(dataProcessingEO);
		if (register.getDataProcessing() == null) {
			register.setDataProcessing(new DataProcessing());
		}
		dataProcessingService.update(register.getDataProcessing(), toDto(id, dataProcessingEO));
		registerService.save(register);
	}

	private Register findRegister(final Long id) {
		return registerService.findNotDeleted(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Register not found"));
	}

	private void validate(final DataProcessingEO eo) {
		choiceValues.requireIdentifiers(eo.getAccessWhoIdentifiers(), "Access who identifier is not valid", ACCESS_WHO_LIST);
		choiceValues.requireIdentifier(eo.getAccessCountIdentifier(), "Access count identifier is not valid", ACCESS_COUNT_LIST);
		choiceValues.requireIdentifier(eo.getPersonCountIdentifier(), "Person count identifier is not valid", PERSON_COUNT_LIST);
		choiceValues.requireIdentifiers(eo.getStorageTimeIdentifiers(), "Storage time identifier is not valid", STORAGE_TIME_LIST);
		if (eo.getPersonCategories() == null) {
			return;
		}
		for (final DataProcessingCategoryEO category : eo.getPersonCategories()) {
			choiceValues.requireIdentifier(category.getCategoryIdentifier(), "Category identifier is not valid", CATEGORIES_LIST);
			choiceValues.requireIdentifiers(category.getInformationIdentifiers(), "Information identifier is not valid",
					PERSON_INFORMATION_LIST, SENSITIVE_PERSON_INFORMATION_LIST);
			if (category.getReceivers() != null) {
				for (final DataProcessingReceiverEO receiver : category.getReceivers()) {
					choiceValues.requireIdentifier(receiver.getIdentifier(), "Receiver identifier is not valid", RECEIVER_LIST);
				}
			}
		}
	}

	private static DataProcessingDTO toDto(final Long registerId, final DataProcessingEO eo) {
		final DataProcessingDTO dto = new DataProcessingDTO();
		dto.setId(registerId);
		dto.setAccessWhoIdentifiers(copyOf(eo.getAccessWhoIdentifiers()));
		dto.setAccessCountIdentifier(eo.getAccessCountIdentifier());
		dto.setPersonCountIdentifier(eo.getPersonCountIdentifier());
		dto.setTypesOfPersonalInformationFreetext(eo.getTypesOfPersonalInformationFreetext());
		dto.setStorageTimeIdentifiers(copyOf(eo.getStorageTimeIdentifiers()));
		dto.setDeletionProcedure(convert(eo.getDeletionProcedure(), DeletionProcedure.class));
		dto.setDeletionProcedureLink(eo.getDeletionProcedureLink());
		dto.setElaboration(eo.getElaboration());
		dto.setDeletionAppliesToAll(eo.isDeletionAppliesToAll());
		dto.setUserManagementProcedure(convert(eo.getUserManagementProcedure(), UserManagementProcedure.class));
		dto.setUserManagementProcedureLink(eo.getUserManagementProcedureLink());
		dto.setLoggingProcedure(convert(eo.getLoggingProcedure(), LoggingProcedure.class));
		dto.setLoggingProcedureLink(eo.getLoggingProcedureLink());
		// The service stores the remarks of the data processing from this field
		dto.setDataProcessingAgreementRemarks(eo.getRemarks());
		// The service leaves the categories alone when the list is null, but a left out list has to clear them
		final List<DataProcessingCategoriesRegisteredDTO> categories = new ArrayList<>();
		if (eo.getPersonCategories() != null) {
			eo.getPersonCategories().forEach(category -> categories.add(toDto(category)));
		}
		dto.setPersonCategoriesRegistered(categories);
		return dto;
	}

	private static DataProcessingCategoriesRegisteredDTO toDto(final DataProcessingCategoryEO eo) {
		final DataProcessingCategoriesRegisteredDTO dto = new DataProcessingCategoriesRegisteredDTO();
		dto.setPersonCategoriesRegisteredIdentifier(eo.getCategoryIdentifier());
		dto.setPersonCategoriesInformationIdentifiers(copyOf(eo.getInformationIdentifiers()));
		dto.setInformationPassedOn(convert(eo.getInformationPassedOn(), InformationPassedOn.class));
		final List<DataProcessingInformationReceiverDTO> receivers = new ArrayList<>();
		if (eo.getReceivers() != null) {
			eo.getReceivers().forEach(receiver -> receivers.add(DataProcessingInformationReceiverDTO.builder()
					.choiceValueIdentifier(receiver.getIdentifier())
					.receiverLocation(convert(receiver.getLocation(), ReceiverLocation.class))
					.build()));
		}
		dto.setInformationReceivers(receivers);
		dto.setInformationPassedOnComment(eo.getReceiverComment());
		dto.setNote(eo.getNote());
		return dto;
	}

	private static Set<String> copyOf(final Set<String> values) {
		return values == null ? new HashSet<>() : new HashSet<>(values);
	}

	private static <E extends Enum<E>> E convert(final Enum<?> source, final Class<E> target) {
		return source == null ? null : Enum.valueOf(target, source.name());
	}
}
