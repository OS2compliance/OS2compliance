package dk.digitalidentity.mapping;

import dk.digitalidentity.model.api.RiskAssessmentEO;
import dk.digitalidentity.model.entity.enums.RiskRevisionInterval;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiskAssessmentRevisionIntervalMappingTest {

	@Test
	void apiEnumHasSameConstantsAsEntityEnum() {
		final List<String> entityValues = Arrays.stream(RiskRevisionInterval.values()).map(Enum::name).toList();
		final List<String> apiValues = Arrays.stream(RiskAssessmentEO.RevisionInterval.values()).map(Enum::name).toList();
		assertEquals(entityValues, apiValues);
	}
}
