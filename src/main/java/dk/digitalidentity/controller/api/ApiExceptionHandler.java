package dk.digitalidentity.controller.api;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import dk.digitalidentity.exception.ChoiceValueException;
import dk.digitalidentity.exception.DpiaTemplateException;
import dk.digitalidentity.exception.LockedFieldsException;
import dk.digitalidentity.exception.StandardStructureException;
import dk.digitalidentity.exception.TaskCompletionException;
import dk.digitalidentity.exception.TaskUpdateException;
import dk.digitalidentity.exception.ThreatInUseException;
import dk.digitalidentity.exception.ThreatNotFoundException;
import dk.digitalidentity.model.api.AssetFieldEO;
import dk.digitalidentity.model.api.ErrorEO;
import dk.digitalidentity.model.entity.enums.ThreatDatabaseType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

import static dk.digitalidentity.Constants.LOCAL_TZ_ID;

/**
 * Translates exceptions from the API controllers into the {@link ErrorEO} bodies promised by the OpenAPI documentation,
 * the {@code GlobalExceptionHandler} only covers the MVC controllers.
 */
@RestControllerAdvice(basePackages = "dk.digitalidentity.controller.api")
@RequiredArgsConstructor
public class ApiExceptionHandler {
	private final ObjectMapper objectMapper;

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorEO> handleResponseStatusException(final ResponseStatusException e, final HttpServletRequest request) {
        return ResponseEntity.status(e.getStatusCode())
                .body(errorEO(e.getStatusCode().value(), e.getReason(), request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorEO> handleValidationException(final MethodArgumentNotValidException e, final HttpServletRequest request) {
        final String message = e.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + " " + fieldError.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining(", "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
    }

	// Spring's own message names our classes, so only the field, the value and the enum values are passed on
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorEO> handleNotReadableException(final HttpMessageNotReadableException e, final HttpServletRequest request) {
		final String message = switch (e.getCause()) {
			// Jackson wraps a syntax error inside a nested object in a mapping exception with a path
			case JsonProcessingException p when p instanceof JsonParseException || p.getCause() instanceof JsonParseException ->
					"The request body is not valid JSON";
			case InvalidFormatException f when !f.getPath().isEmpty() ->
					"Invalid value '" + f.getValue() + "' for the field '" + fieldPath(f) + "'" + validValues(f);
			case JsonMappingException m when !m.getPath().isEmpty() -> "The field '" + fieldPath(m) + "' could not be read" + validValues(m);
			case null, default -> "The request body is missing or could not be read";
		};
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
	}

	@ExceptionHandler(TaskCompletionException.class)
	public ResponseEntity<ErrorEO> handleTaskCompletionException(final TaskCompletionException e, final HttpServletRequest request) {
		final String message = switch (e.getReason()) {
			case ALREADY_COMPLETED -> "The task is already completed";
			case COMMENT_REQUIRED -> "A comment is required unless the result is that no error was found";
		};
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
	}

	@ExceptionHandler(ThreatNotFoundException.class)
	public ResponseEntity<ErrorEO> handleThreatNotFoundException(final ThreatNotFoundException e, final HttpServletRequest request) {
		final String message = e.getType() == ThreatDatabaseType.CATALOG
				? "Threat " + e.getThreat() + " does not belong to a selected catalog"
				: "Custom threat " + e.getThreat() + " does not exist";
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
	}

	@ExceptionHandler(TaskUpdateException.class)
	public ResponseEntity<ErrorEO> handleTaskUpdateException(final TaskUpdateException e, final HttpServletRequest request) {
		final String message = switch (e.getReason()) {
			case ALREADY_COMPLETED -> "The task is already completed";
			case START_DATE_AFTER_DEADLINE -> "Start date cannot be after the deadline";
		};
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
	}

	@ExceptionHandler(StandardStructureException.class)
	public ResponseEntity<ErrorEO> handleStandardStructureException(final StandardStructureException e, final HttpServletRequest request) {
		final HttpStatus status = switch (e.getReason()) {
			case INVALID_NUMBER, INVALID_ORDER -> HttpStatus.BAD_REQUEST;
			case DUPLICATE_NUMBER, IDENTIFIER_TAKEN, NO_FREE_IDENTIFIER, CONCURRENT_CREATION -> HttpStatus.CONFLICT;
		};
		final String message = switch (e.getReason()) {
			case INVALID_NUMBER -> "The number must contain between 1 and 9 digits";
			case DUPLICATE_NUMBER -> "Another group already has the number " + e.getDetail();
			case IDENTIFIER_TAKEN -> "A section with the identifier '" + e.getDetail() + "' already exists";
			case NO_FREE_IDENTIFIER, CONCURRENT_CREATION -> "The section could not be created, try again";
			case INVALID_ORDER -> "The list has to contain every section of the group exactly once";
		};
		return ResponseEntity.status(status).body(errorEO(status.value(), message, request));
	}

	@ExceptionHandler(DpiaTemplateException.class)
	public ResponseEntity<ErrorEO> handleDpiaTemplateException(final DpiaTemplateException e, final HttpServletRequest request) {
		final String message = switch (e.getReason()) {
			case CANNOT_OPT_OUT -> "The organisation cannot opt out of this section";
		};
		return ResponseEntity.status(HttpStatus.BAD_REQUEST)
				.body(errorEO(HttpStatus.BAD_REQUEST.value(), message, request));
	}

	@ExceptionHandler(ChoiceValueException.class)
	public ResponseEntity<ErrorEO> handleChoiceValueException(final ChoiceValueException e, final HttpServletRequest request) {
		final HttpStatus status = switch (e.getReason()) {
			case LIST_NOT_CUSTOMIZABLE, VALUE_NOT_EDITABLE -> HttpStatus.BAD_REQUEST;
			case DUPLICATE_IDENTIFIER, IN_USE -> HttpStatus.CONFLICT;
		};
		final String message = switch (e.getReason()) {
			case LIST_NOT_CUSTOMIZABLE -> "The choice list is not customizable";
			case VALUE_NOT_EDITABLE -> "The value comes with OS2compliance and cannot be deleted";
			case DUPLICATE_IDENTIFIER -> "A value with the identifier '" + e.getDetail() + "' already exists";
			case IN_USE -> "The value is in use and cannot be deleted";
		};
		return ResponseEntity.status(status).body(errorEO(status.value(), message, request));
	}

	@ExceptionHandler(LockedFieldsException.class)
	public ResponseEntity<ErrorEO> handleLockedFieldsException(final LockedFieldsException e, final HttpServletRequest request) {
		final String fields = e.getLockedFields().entrySet().stream()
				.map(locked -> AssetFieldEO.of(locked.getKey()).getApiName() + " (" + Objects.requireNonNullElse(locked.getValue().name(), "another API key") + ")")
				.collect(Collectors.joining(", "));
		final ErrorEO error = errorEO(HttpStatus.UNPROCESSABLE_ENTITY.value(), "Maintained by another system: " + fields, request);
		error.setLockedFields(e.getLockedFields().keySet().stream().map(AssetFieldEO::of).toList());
		return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(error);
	}

	@ExceptionHandler(ThreatInUseException.class)
	public ResponseEntity<ErrorEO> handleThreatInUseException(final ThreatInUseException e, final HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(errorEO(HttpStatus.CONFLICT.value(), "The threat has been answered in a risk assessment and cannot be deleted", request));
	}

	private static String fieldPath(final JsonMappingException e) {
		final StringBuilder path = new StringBuilder();
		for (final JsonMappingException.Reference reference : e.getPath()) {
			if (reference.getFieldName() == null) {
				path.append('[').append(reference.getIndex()).append(']');
			} else {
				path.append(path.isEmpty() ? "" : ".").append(reference.getFieldName());
			}
		}
		return path.toString();
	}

	private String validValues(final JsonMappingException e) {
		if (!(e instanceof MismatchedInputException m) || m.getTargetType() == null || !m.getTargetType().isEnum()) {
			return "";
		}
		return Arrays.stream(m.getTargetType().getEnumConstants())
				// as Jackson writes them, since an enum with @JsonValue is read by that value and not by its name
				.map(constant -> objectMapper.convertValue(constant, String.class))
				.collect(Collectors.joining(", ", ", valid values are [", "]"));
	}

    private static ErrorEO errorEO(final int status, final String message, final HttpServletRequest request) {
        return ErrorEO.builder()
                .timestamp(OffsetDateTime.now(LOCAL_TZ_ID))
                .status(status)
                .error(message)
                .path(request.getRequestURI())
                .build();
    }

}
