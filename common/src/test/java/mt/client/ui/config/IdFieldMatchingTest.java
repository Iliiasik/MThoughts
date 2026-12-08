package mt.client.ui.config;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IdFieldMatchingTest {

    private static final List<String> IDS = List.of("minecraft:speed", "minecraft:night_vision", "farmersdelight:comfort");
    private static final Map<String, String> NAMES = Map.of(
            "minecraft:speed", "Speed", "minecraft:night_vision", "Night Vision", "farmersdelight:comfort", "Comfort");
    private static final Function<String, String> NAME = NAMES::get;

    @Test
    void emptyFieldShowsEverything() {
        assertEquals(IDS, IdField.matching(IDS, NAME, ""));
    }

    @Test
    void matchesPartOfTheIdOrTheShownName() {
        assertEquals(List.of("minecraft:night_vision"), IdField.matching(IDS, NAME, "vision"));
        assertEquals(List.of("farmersdelight:comfort"), IdField.matching(IDS, NAME, "farmers"));
        assertEquals(List.of("minecraft:night_vision"), IdField.matching(IDS, NAME, "Night V"));
    }

    @Test
    void searchIgnoresCase() {
        assertEquals(List.of("minecraft:speed"), IdField.matching(IDS, NAME, "SPEED"));
    }

    @Test
    void anExactIdIsNotSuggestedAgain() {
        assertEquals(List.of(), IdField.matching(IDS, NAME, "minecraft:speed"));
    }

    @Test
    void unknownTextFindsNothing() {
        assertEquals(List.of(), IdField.matching(IDS, NAME, "teleport"));
    }
}
