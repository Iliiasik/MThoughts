package mt.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMigrationTest {

    private static MidnightThoughtsConfig read(String json) {
        return new Gson().fromJson(ConfigMigration.upgrade(json), MidnightThoughtsConfig.class);
    }

    @Test
    void aSummarySwitchedOffInsideTheOverlayStaysOff() {
        String old = "{\"sleepOverlay\": {\"enableDailySummaryScreen\": false, \"fadeInDurationMs\": 777}}";

        assertFalse(read(old).getSummary().enabled);
        assertEquals(777, read(old).getSleepOverlay().fadeInDurationMs);
        assertFalse(ConfigMigration.upgrade(old).contains("enableDailySummaryScreen"));
        assertTrue(read("{\"sleepOverlay\": {\"enableDailySummaryScreen\": true}}").getSummary().enabled);
    }

    @Test
    void theNewSummarySectionWinsOverTheOldSwitch() {
        assertTrue(read("{\"sleepOverlay\": {\"enableDailySummaryScreen\": false}, \"summary\": {\"enabled\": true}}")
                .getSummary().enabled);
    }

    @Test
    void pointsSetInsideMvpMoveToScoring() {
        String old = "{\"mvp\": {\"minScoreRequired\": 42, \"pointsPerDistance100\": 11, \"pointsPerBlock\": 12, "
                + "\"pointsPerMob\": 13, \"pointsPerJump10\": 14, \"penaltyPerDeath\": 15}}";
        MidnightThoughtsConfig.ScoringSettings scoring = read(old).getScoring();

        assertEquals(List.of(11, 12, 13, 14, 15), List.of(scoring.pointsPerDistance100, scoring.pointsPerBlock,
                scoring.pointsPerMob, scoring.pointsPerJump10, scoring.penaltyPerDeath));
        assertEquals(42, read(old).getMvp().minScoreRequired);
        JsonObject moved = JsonParser.parseString(ConfigMigration.upgrade(old)).getAsJsonObject();
        assertEquals(Set.of("minScoreRequired"), moved.getAsJsonObject("mvp").keySet());
    }

    @Test
    void theNewScoringSectionWinsOverPointsLeftInsideMvp() {
        assertEquals(7, read("{\"mvp\": {\"pointsPerMob\": 77}, \"scoring\": {\"pointsPerMob\": 7}}").getScoring().pointsPerMob);
    }

    @Test
    void theNightmareGlowStartsWithTheValueOfTheStarDust() {
        MidnightThoughtsConfig.SleepOverlaySettings off = read("{\"sleepOverlay\": {\"enableStarDust\": false}}").getSleepOverlay();
        assertFalse(off.enableStarDust);
        assertFalse(off.enableNightmareGlow);

        MidnightThoughtsConfig.SleepOverlaySettings split = read(
                "{\"sleepOverlay\": {\"enableStarDust\": false, \"enableNightmareGlow\": true}}").getSleepOverlay();
        assertFalse(split.enableStarDust);
        assertTrue(split.enableNightmareGlow);
    }

    @Test
    void renamedKeysAreReadByTheirOldNamesAndSavedByTheNewOnes() {
        MidnightThoughtsConfig config = read(
                "{\"sleepOverlay\": {\"enableOverlay\": false}, \"mvp\": {\"mvpWellRestedDurationMinutes\": 42}}");
        assertFalse(config.getSleepOverlay().enabled);
        assertEquals(42, config.getMvp().wellRestedDurationMinutes);

        JsonObject saved = JsonParser.parseString(config.toJson()).getAsJsonObject();
        assertFalse(saved.getAsJsonObject("sleepOverlay").get("enabled").getAsBoolean());
        assertFalse(saved.getAsJsonObject("sleepOverlay").has("enableOverlay"));
        assertEquals(42, saved.getAsJsonObject("mvp").get("wellRestedDurationMinutes").getAsInt());
        assertFalse(saved.getAsJsonObject("mvp").has("mvpWellRestedDurationMinutes"));
    }

    @Test
    void theNewNameWinsOverTheOldOne() {
        assertEquals("{\"sleepOverlay\":{\"enabled\":true}}", ConfigMigration.upgrade("{\"sleepOverlay\":{\"enableOverlay\":true}}"));
        assertTrue(read("{\"sleepOverlay\": {\"enabled\": true, \"enableOverlay\": false}}").getSleepOverlay().enabled);
    }

    @Test
    void aFileWithNothingToMoveIsLeftUntouched() {
        for (String json : new String[]{"", "[]", "{}", "{\"mvp\":null}", "{\"mvp\":{}}", "{\"mvp\":7}", "{\"sleepOverlay\":5}",
                "{\"sleepOverlay\":{}}", "{\"sleepOverlay\":null,\"ui\":null}", "{\"mvp\":{\"minScoreRequired\":5}}"}) {
            assertEquals(json, ConfigMigration.upgrade(json));
        }
        String current = MidnightThoughtsConfig.defaults().toJson();
        assertEquals(JsonParser.parseString(current), JsonParser.parseString(ConfigMigration.upgrade(current)));
    }

    @Test
    void sectionsWrittenAsNullStayNullWhileMoving() {
        assertTrue(ConfigMigration.upgrade("{\"sleepOverlay\": {\"enableStarDust\": true}, \"mvp\": null}")
                .contains("\"mvp\":null"));
    }
}
