package mt.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMigrationTest {

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static void assertUpgraded(String expected, String old) {
        assertEquals(json(expected), json(ConfigMigration.upgrade(old)));
    }

    @Test
    void everyMovedKeyOfAnOldFileKeepsItsValue() {
        assertUpgraded("""
                {
                  "sleepOverlay": { "fadeInDurationMs": 777, "enableStarDust": false, "enabled": false, "enableNightmareGlow": false },
                  "ui": { "theme": "tech", "showSummary": false },
                  "personal": { "summaryScale": 3, "showComfortTooltip": false },
                  "scoring": {
                    "pointsPerDistance100": 11, "pointsPerBlock": 12, "pointsPerMob": 13, "pointsPerJump10": 14, "penaltyPerDeath": 15,
                    "mvp": { "enabled": false, "minScoreRequired": 42, "wellRestedDurationMinutes": 92 },
                    "experience": { "enabled": false, "experiencePerPoint": 0.5, "maxExperiencePerSleep": 7 }
                  },
                  "comfort": { "scanRadius": 4 }
                }
                """, """
                {
                  "sleepOverlay": { "fadeInDurationMs": 777, "enableStarDust": false, "enableOverlay": false, "enableDailySummaryScreen": false },
                  "ui": { "theme": "tech", "summaryScale": 3, "showComfortTooltip": false },
                  "mvp": {
                    "enabled": false, "minScoreRequired": 42, "mvpWellRestedDurationMinutes": 92,
                    "pointsPerDistance100": 11, "pointsPerBlock": 12, "pointsPerMob": 13, "pointsPerJump10": 14, "penaltyPerDeath": 15
                  },
                  "experience": { "enabled": false, "experiencePerPoint": 0.5, "maxExperiencePerSleep": 7 },
                  "comfort": { "scanRadius": 4 }
                }
                """);
    }

    @Test
    void everyNewPlaceIsARealOption() {
        JsonObject known = json(MidnightThoughtsConfig.defaults().toJson());
        JsonObject moved = json(ConfigMigration.upgrade("""
                {
                  "sleepOverlay": { "enableOverlay": true, "enableDailySummaryScreen": true, "enableStarDust": true },
                  "ui": { "summaryScale": 1, "showComfortTooltip": true },
                  "mvp": {
                    "enabled": true, "minScoreRequired": 10, "mvpWellRestedDurationMinutes": 21,
                    "pointsPerDistance100": 2, "pointsPerBlock": 3, "pointsPerMob": 15, "pointsPerJump10": 1, "penaltyPerDeath": 30
                  },
                  "experience": { "enabled": true, "experiencePerPoint": 0.03, "maxExperiencePerSleep": 0 }
                }
                """));

        for (String section : moved.keySet()) {
            JsonObject options = moved.getAsJsonObject(section);
            for (String option : options.keySet()) {
                assertEquals(known.getAsJsonObject(section).get(option), options.get(option), section + "." + option);
            }
        }
        assertEquals(known.get("scoring"), moved.get("scoring"));
        assertEquals(known.get("personal"), moved.get("personal"));
    }

    @Test
    void theNewPlaceWinsOverTheOldOne() {
        assertUpgraded("""
                {
                  "sleepOverlay": { "enabled": true, "enableStarDust": false, "enableNightmareGlow": true },
                  "ui": { "showSummary": true },
                  "personal": { "summaryScale": 4 },
                  "scoring": { "pointsPerMob": 7, "mvp": { "minScoreRequired": 5 }, "experience": {} }
                }
                """, """
                {
                  "sleepOverlay": {
                    "enabled": true, "enableOverlay": false, "enableDailySummaryScreen": false,
                    "enableStarDust": false, "enableNightmareGlow": true
                  },
                  "ui": { "showSummary": true, "summaryScale": 2 },
                  "personal": { "summaryScale": 4 },
                  "mvp": { "pointsPerMob": 77, "minScoreRequired": 99 },
                  "experience": { "enabled": false },
                  "scoring": { "pointsPerMob": 7, "mvp": { "minScoreRequired": 5 }, "experience": {} }
                }
                """);
    }

    @Test
    void aSectionWrittenAsNullStillReceivesAMovedValue() {
        assertUpgraded("{\"sleepOverlay\": {}, \"ui\": {\"showSummary\": false}}",
                "{\"sleepOverlay\": {\"enableDailySummaryScreen\": false}, \"ui\": null}");
    }

    @Test
    void aFileWithNothingToMoveIsLeftUntouched() {
        for (String text : new String[]{"", "[]", "{}", "7", "{\"sleepOverlay\":5}", "{\"sleepOverlay\":{}}",
                "{\"sleepOverlay\":null,\"ui\":null}", "{\"ui\":7}", "{\"scoring\":{\"mvp\":{\"minScoreRequired\":5}}}"}) {
            assertEquals(text, ConfigMigration.upgrade(text));
        }
        String current = MidnightThoughtsConfig.defaults().toJson();
        assertEquals(json(current), json(ConfigMigration.upgrade(current)));
    }

    @Test
    void aBrokenSectionIsNotReplacedWhileMoving() {
        assertEquals("{\"sleepOverlay\":{},\"ui\":7}",
                ConfigMigration.upgrade("{\"sleepOverlay\":{\"enableDailySummaryScreen\":false},\"ui\":7}"));
        assertEquals("{\"scoring\":{\"mvp\":7}}", ConfigMigration.upgrade("{\"mvp\":7}"));
    }

    @Test
    void anUpgradedFileIsReadWithTheOldChoices() {
        MidnightThoughtsConfig config = new Gson().fromJson(ConfigMigration.upgrade(
                "{\"sleepOverlay\": {\"enableStarDust\": false}, \"mvp\": {\"enabled\": false, \"pointsPerMob\": 40}}"),
                MidnightThoughtsConfig.class);

        assertFalse(config.getSleepOverlay().enableStarDust);
        assertFalse(config.getSleepOverlay().enableNightmareGlow);
        assertFalse(config.getMvp().enabled);
        assertEquals(40, config.getScoring().pointsPerMob);
        assertTrue(config.getExperience().enabled);
    }
}
