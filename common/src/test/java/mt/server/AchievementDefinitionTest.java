package mt.server;

import mt.common.LocalizedText;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AchievementDefinitionTest {

    private static AchievementDefinition achievement(String id, String name) {
        AchievementDefinition definition = new AchievementDefinition();
        definition.id = id;
        definition.name = name == null ? null : LocalizedText.of(name);
        return definition;
    }

    private static AchievementDefinition withJumps(Integer eq, Integer min, Integer max) {
        AchievementDefinition definition = achievement("jumper", "Jumper");
        definition.conditions = new AchievementDefinition.Conditions();
        definition.conditions.jumpsEq = eq;
        definition.conditions.jumpsMin = min;
        definition.conditions.jumpsMax = max;
        return definition;
    }

    @Test
    void aValidAchievementHasNoProblem() {
        assertNull(achievement("night_owl", "Night owl").problem());
        assertNull(withJumps(null, 3, 3).problem());
        assertNull(withJumps(0, null, AchievementDefinition.MAX_VALUE).problem());
    }

    @Test
    void theIdIsCheckedFirst() {
        assertEquals(AchievementDefinition.Problem.ID, achievement(null, null).problem());
        assertEquals(AchievementDefinition.Problem.ID, achievement("Bad-Id", "Name").problem());
    }

    @Test
    void aMissingOrBlankNameIsANameProblem() {
        assertEquals(AchievementDefinition.Problem.NAME, achievement("ok", null).problem());
        assertEquals(AchievementDefinition.Problem.NAME, achievement("ok", " ").problem());
    }

    @Test
    void badConditionsAreARangeProblem() {
        assertEquals(AchievementDefinition.Problem.RANGE, withJumps(null, 5, 4).problem());
        assertEquals(AchievementDefinition.Problem.RANGE, withJumps(-1, null, null).problem());
        assertEquals(AchievementDefinition.Problem.RANGE, withJumps(null, null, AchievementDefinition.MAX_VALUE + 1).problem());
    }

    @Test
    void problemKeysMatchTheEditorMessages() {
        assertEquals("id", AchievementDefinition.Problem.ID.key());
        assertEquals("name", AchievementDefinition.Problem.NAME.key());
        assertEquals("range", AchievementDefinition.Problem.RANGE.key());
    }
}
