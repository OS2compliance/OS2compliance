package db.migration;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class V1_155__remove_comma_from_choice_identifiersTest {
    private static final Map<String, String> RENAMES = Map.of(
            "list-Kan ikke, gemmes-1", "list-Kan ikke gemmes-1",
            "list-A,B-2", "list-AB-2");

    @Test
    public void replacesSplitPartsOfEveryRenamedIdentifier() {
        assertThat(V1_155__remove_comma_from_choice_identifiers.repair("gemmes-1,list-Andet-3,list-A,list-Kan ikke,B-2", RENAMES).split(","))
                .containsExactlyInAnyOrder("list-Andet-3", "list-Kan ikke gemmes-1", "list-AB-2");
    }

    @Test
    public void leavesSetWithoutAllPartsUnchanged() {
        assertThat(V1_155__remove_comma_from_choice_identifiers.repair("list-Kan ikke,list-Andet-3", RENAMES))
                .isEqualTo("list-Kan ikke,list-Andet-3");
    }
}
