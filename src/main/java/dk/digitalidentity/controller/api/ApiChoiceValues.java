package dk.digitalidentity.controller.api;

import dk.digitalidentity.model.entity.ChoiceValue;
import dk.digitalidentity.service.ChoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Looks up and validates choice list values referenced by API clients, answering 400 for unknown ones.
 */
@Component
@RequiredArgsConstructor
public class ApiChoiceValues {
	private final ChoiceService choiceService;

	public ChoiceValue find(final String listIdentifier, final String identifier, final String notFoundMessage) {
		return choiceService.findChoiceValuesForListIdentifier(listIdentifier).stream()
				.filter(value -> identifier.equals(value.getIdentifier()))
				.findAny()
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, notFoundMessage));
	}

	public void requireIdentifier(final String identifier, final String notFoundMessage, final String... listIdentifiers) {
		if (identifier != null) {
			requireIdentifiers(List.of(identifier), notFoundMessage, listIdentifiers);
		}
	}

	/**
	 * Every identifier has to belong to at least one of the lists.
	 */
	public void requireIdentifiers(final Collection<String> identifiers, final String notFoundMessage, final String... listIdentifiers) {
		if (identifiers == null || identifiers.isEmpty()) {
			return;
		}
		final Set<String> valid = Arrays.stream(listIdentifiers)
				.flatMap(list -> choiceService.findChoiceValuesForListIdentifier(list).stream())
				.map(ChoiceValue::getIdentifier)
				.collect(Collectors.toSet());
		if (!valid.containsAll(identifiers)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, notFoundMessage);
		}
	}
}
