package mt.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import mt.cache.ServerConfigCache;
import mt.network.packet.SyncConfigPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MidnightThoughtsConfigTest {

    private static final Gson GSON = new Gson();

    @TempDir
    Path gameDir;

    private String previousUserDir;

    @BeforeEach
    void redirectGameDirectory() {
        previousUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", gameDir.toString());
    }

    @AfterEach
    void restoreGameDirectory() {
        System.setProperty("user.dir", previousUserDir);
    }

    private Path configFile() {
        return gameDir.resolve("config").resolve("midnightthoughts").resolve("midnightthoughts.json");
    }

    private Path brokenFile() {
        return gameDir.resolve("config").resolve("midnightthoughts").resolve("midnightthoughts.json.broken");
    }

    private void writeConfig(String json) throws IOException {
        Path file = configFile();
        Files.createDirectories(file.getParent());
        Files.writeString(file, json, StandardCharsets.UTF_8);
    }

    private JsonObject readConfig() throws IOException {
        return GSON.fromJson(Files.readString(configFile(), StandardCharsets.UTF_8), JsonObject.class);
    }

    @Test
    void missingFileProducesDefaultsAndWritesThemOut() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config);
        assertTrue(Files.isRegularFile(configFile()), "config file was not created");
        assertEquals(6000, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertEquals(8000, config.getSleepOverlay().maxSlideDisplayTimeMs);
        assertEquals("classic", config.getUi().theme);
        assertEquals(5, config.getWellRested().levels.size());
    }

    @Test
    void anUnchangedConfigIsNotWrittenAgain() throws IOException {
        MidnightThoughtsConfig.load();
        FileTime written = FileTime.fromMillis(1_000_000L);
        Files.setLastModifiedTime(configFile(), written);

        MidnightThoughtsConfig.load();

        assertEquals(written, Files.getLastModifiedTime(configFile()), "the config was written again without changes");
    }

    @Test
    void aHandFormattedConfigKeepsItsFormatting() throws IOException {
        MidnightThoughtsConfig.load();
        String compact = new Gson().toJson(readConfig());
        writeConfig(compact);

        MidnightThoughtsConfig.load();

        assertEquals(compact, Files.readString(configFile(), StandardCharsets.UTF_8));
    }

    @Test
    void aConfigMissingASectionIsCompletedOnDisk() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":5000}}");

        MidnightThoughtsConfig.load();

        JsonObject stored = readConfig();
        assertEquals(5000, stored.getAsJsonObject("sleepOverlay").get("minSlideDisplayTimeMs").getAsInt());
        assertTrue(stored.has("comfort"), "the missing comfort section was not written out");
    }

    @Test
    void malformedJsonIsBackedUpAndRegenerated() throws IOException {
        writeConfig("{ this is not json ");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config);
        assertTrue(Files.isRegularFile(brokenFile()), "broken config was not backed up");
        assertEquals(6000, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertTrue(Files.isRegularFile(configFile()), "config was not regenerated");
    }

    @Test
    void wrongValueTypeIsBackedUpAndRegenerated() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":\"not a number\"}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config);
        assertTrue(Files.isRegularFile(brokenFile()), "broken config was not backed up");
        assertEquals(6000, config.getSleepOverlay().minSlideDisplayTimeMs);
    }

    @Test
    void emptyFileFallsBackToDefaults() throws IOException {
        writeConfig("");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config);
        assertEquals(6000, config.getSleepOverlay().minSlideDisplayTimeMs);
    }

    @Test
    void jsonNullFallsBackToDefaults() throws IOException {
        writeConfig("null");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config);
        assertEquals(6000, config.getSleepOverlay().minSlideDisplayTimeMs);
    }

    @Test
    void hugeIntegersAreClamped() throws IOException {
        writeConfig("""
                {
                  "sleepOverlay": {
                    "minSlideDisplayTimeMs": 2147483647,
                    "maxSlideDisplayTimeMs": 2147483647,
                    "fadeInDurationMs": 999999999,
                    "fadeOutDurationMs": -999999999,
                    "overlayFadeInMs": 999999999,
                    "overlayFadeOutMs": -999999999
                  },
                  "comfort": { "scanRadius": 1000 },
                  "scoring": { "mvp": { "wellRestedDurationMinutes": 100000 } }
                }
                """);

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(60000, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertEquals(60000, config.getSleepOverlay().maxSlideDisplayTimeMs);
        assertEquals(1000, config.getSleepOverlay().fadeInDurationMs);
        assertEquals(0, config.getSleepOverlay().fadeOutDurationMs);
        assertEquals(1000, config.getSleepOverlay().overlayFadeInMs);
        assertEquals(0, config.getSleepOverlay().overlayFadeOutMs);
        assertEquals(8, config.getComfort().scanRadius);
        assertEquals(1440, config.getMvp().wellRestedDurationMinutes);
    }

    @Test
    void negativeAndOversizedOpacitiesAreClamped() throws IOException {
        writeConfig("""
                {
                  "sleepOverlay": {
                    "overlayOpacity": -3.5,
                    "textOpacity": 42.0,
                    "imageOpacity": 0.5,
                    "specialSlideChance": 7.0
                  }
                }
                """);

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(0.0f, config.getSleepOverlay().overlayOpacity);
        assertEquals(1.0f, config.getSleepOverlay().textOpacity);
        assertEquals(0.5f, config.getSleepOverlay().imageOpacity);
        assertEquals(1.0f, config.getSleepOverlay().specialSlideChance);
    }

    @Test
    void nonFiniteFloatsNeverSurviveValidation() throws IOException {
        writeConfig("""
                {
                  "sleepOverlay": {
                    "overlayOpacity": 1e40,
                    "textOpacity": -1e40,
                    "imageOpacity": 1e40
                  }
                }
                """);

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();
        MidnightThoughtsConfig.SleepOverlaySettings overlay = config.getSleepOverlay();

        for (float value : new float[]{overlay.overlayOpacity, overlay.textOpacity, overlay.imageOpacity}) {
            assertTrue(Float.isFinite(value), "opacity is not finite");
            assertTrue(value >= 0.0f && value <= 1.0f, "opacity out of range: " + value);
        }
    }

    @Test
    void maxDisplayTimeIsRaisedAboveMin() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":9000,\"maxSlideDisplayTimeMs\":1000}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(9000, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertEquals(9000, config.getSleepOverlay().maxSlideDisplayTimeMs);
        assertTrue(config.getSleepOverlay().maxSlideDisplayTimeMs >= config.getSleepOverlay().minSlideDisplayTimeMs);
    }

    @Test
    void slideTimeStaysWithinTheConfiguredRange() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":5000,\"maxSlideDisplayTimeMs\":5200}}");
        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        for (int i = -10; i <= 20; i++) {
            int value = config.getSlideDisplayTime(i / 10.0f);
            assertTrue(value >= 5000 && value <= 5200, "slide time out of range: " + value);
        }
    }

    @Test
    void equalMinAndMaxDoNotThrow() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":7000,\"maxSlideDisplayTimeMs\":7000}}");
        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        for (int i = 0; i <= 10; i++) {
            assertEquals(7000, config.getSlideDisplayTime(i / 10.0f));
        }
    }

    @Test
    void unknownThemeIsResetToClassic() throws IOException {
        writeConfig("{\"ui\":{\"theme\":\"holographic\"}}");

        assertEquals("classic", MidnightThoughtsConfig.load().getUi().theme);
    }

    @Test
    void nullThemeIsResetToClassic() throws IOException {
        writeConfig("{\"ui\":{\"theme\":null}}");

        assertEquals("classic", MidnightThoughtsConfig.load().getUi().theme);
    }

    @Test
    void onlyTheFourShippedThemesAreValid() {
        for (String theme : new String[]{"classic", "magic", "tech", "vanilla"}) {
            assertTrue(MidnightThoughtsConfigValidation.isValidTheme(theme), theme + " must be valid");
        }
        for (String theme : new String[]{"banana", "", "CLASSIC", "classic ", "../evil"}) {
            assertFalse(MidnightThoughtsConfigValidation.isValidTheme(theme),
                    "\"" + theme + "\" must not reach a texture path");
        }
    }

    @Test
    void unknownHudPositionIsResetToLeft() throws IOException {
        writeConfig("{\"ui\":{\"wellRestedHudPosition\":\"floating\"}}");

        assertEquals("left", MidnightThoughtsConfig.load().getUi().wellRestedHudPosition);
    }

    @Test
    void allHudPositionsArePreserved() throws IOException {
        for (String position : new String[]{"left", "bar", "right"}) {
            writeConfig("{\"ui\":{\"wellRestedHudPosition\":\"" + position + "\"}}");
            assertEquals(position, MidnightThoughtsConfig.load().getUi().wellRestedHudPosition);
        }
    }

    @Test
    void theSleepingHudOnlyGoesToTheUpperCorners() throws IOException {
        for (String position : List.of("left", "right")) {
            writeConfig("{\"ui\":{\"sleepingPlayersHudPosition\":\"" + position + "\"}}");
            assertEquals(position, MidnightThoughtsConfig.load().getUi().sleepingPlayersHudPosition);
        }
        for (String wrong : List.of("\"bar\"", "\"floating\"", "null")) {
            writeConfig("{\"ui\":{\"sleepingPlayersHudPosition\":" + wrong + "}}");
            assertEquals("left", MidnightThoughtsConfig.load().getUi().sleepingPlayersHudPosition, wrong);
        }
    }

    @Test
    void theOldSummarySwitchIsMovedWhenTheFileIsLoaded() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"enableDailySummaryScreen\":false,\"enableOverlay\":false}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertFalse(config.getUi().showSummary);
        assertFalse(config.getSleepOverlay().enabled);
        assertFalse(readConfig().getAsJsonObject("ui").get("showSummary").getAsBoolean());
        assertFalse(readConfig().getAsJsonObject("sleepOverlay").has("enableDailySummaryScreen"));
    }

    @Test
    void unknownHudStyleIsResetToMoonlight() throws IOException {
        writeConfig("{\"ui\":{\"wellRestedHudStyle\":\"../evil\"}}");

        assertEquals("moonlight", MidnightThoughtsConfig.load().getUi().wellRestedHudStyle);
    }

    @Test
    void hudStyleDefaultsToMoonlightAndEveryStyleIsPreserved() throws IOException {
        writeConfig("{}");
        assertEquals("moonlight", MidnightThoughtsConfig.load().getUi().wellRestedHudStyle);
        for (String style : new String[]{"moonlight", "amber"}) {
            writeConfig("{\"ui\":{\"wellRestedHudStyle\":\"" + style + "\"}}");
            assertEquals(style, MidnightThoughtsConfig.load().getUi().wellRestedHudStyle);
        }
    }

    @Test
    void summaryScaleDefaultsToOne() throws IOException {
        writeConfig("{}");

        assertEquals(1, MidnightThoughtsConfig.load().getPersonal().summaryScale);
    }

    @Test
    void removedSummaryStyleIsIgnored() throws IOException {
        writeConfig("{\"ui\":{\"summaryStyle\":\"picture\",\"summaryScale\":2}}");
        assertEquals(2, MidnightThoughtsConfig.load().getPersonal().summaryScale);
    }

    @Test
    void summaryScaleIsClampedToItsRange() throws IOException {
        writeConfig("{\"personal\":{\"summaryScale\":-3}}");
        assertEquals(MidnightThoughtsConfig.SUMMARY_SCALE_AUTO, MidnightThoughtsConfig.load().getPersonal().summaryScale);

        writeConfig("{\"personal\":{\"summaryScale\":99}}");
        assertEquals(MidnightThoughtsConfig.SUMMARY_SCALE_MAX, MidnightThoughtsConfig.load().getPersonal().summaryScale);

        for (int scale = MidnightThoughtsConfig.SUMMARY_SCALE_AUTO; scale <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; scale++) {
            writeConfig("{\"personal\":{\"summaryScale\":" + scale + "}}");
            assertEquals(scale, MidnightThoughtsConfig.load().getPersonal().summaryScale);
        }
    }

    @Test
    void aLevelWithoutAnAttributeListFallsBackToDefaults() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": { "durationMinutes": 4 }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);

        assertEquals(4, level.durationMinutes, "an explicit value must survive the fallback");
        assertFalse(level.attributes.isEmpty(), "a missing list must not leave the level without bonuses");
        assertNotNull(findBonus(level, MidnightThoughtsConfig.ATTRIBUTE_MOVEMENT_SPEED));
        assertNotNull(findBonus(level, MidnightThoughtsConfig.ATTRIBUTE_MAX_HEALTH));
    }

    @Test
    void attributeBonusValuesAreClamped() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": {
                        "attributes": [
                          { "id": "minecraft:generic.luck", "operation": "nonsense",
                            "phase1": 99999.0, "phase2": -99999.0, "phase3": 2.0 }
                        ]
                      }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);
        MidnightThoughtsConfig.AttributeBonus luck = findBonus(level, "minecraft:generic.luck");

        assertEquals(10000.0f, luck.phase1);
        assertEquals(-10000.0f, luck.phase2);
        assertEquals(2.0f, luck.phase3);
        assertEquals(MidnightThoughtsConfig.OPERATION_ADD_VALUE, luck.operation,
                "an unknown operation must fall back to add_value");
    }

    @Test
    void onlyFlatBonusesAreShownAsTheyAreStored() {
        assertEquals(1f, MidnightThoughtsConfig.attributeBonusScale(MidnightThoughtsConfig.OPERATION_ADD_VALUE));
        assertEquals(100f, MidnightThoughtsConfig.attributeBonusScale(MidnightThoughtsConfig.OPERATION_MULTIPLIED_BASE));
        assertEquals(100f, MidnightThoughtsConfig.attributeBonusScale(MidnightThoughtsConfig.OPERATION_MULTIPLIED_TOTAL));
        assertEquals(10000f, MidnightThoughtsConfig.attributeBonusLimit(MidnightThoughtsConfig.OPERATION_ADD_VALUE));
        assertEquals(100f, MidnightThoughtsConfig.attributeBonusLimit(MidnightThoughtsConfig.OPERATION_MULTIPLIED_TOTAL));
    }

    @Test
    void oldOperationNamesAreRenamedAndPercentBonusesKeepTheEditorRange() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": {
                        "attributes": [
                          { "id": "minecraft:generic.luck", "operation": "addition", "phase1": 5.0 },
                          { "id": "minecraft:generic.armor", "operation": "Multiply_Base",
                            "phase1": 500.0, "phase2": -500.0, "phase3": 0.5 },
                          { "id": "minecraft:generic.armor_toughness", "operation": "multiply_total", "phase1": 100.0 }
                        ]
                      }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);
        MidnightThoughtsConfig.AttributeBonus luck = findBonus(level, "minecraft:generic.luck");
        MidnightThoughtsConfig.AttributeBonus armor = findBonus(level, "minecraft:generic.armor");
        MidnightThoughtsConfig.AttributeBonus toughness = findBonus(level, "minecraft:generic.armor_toughness");

        assertEquals(MidnightThoughtsConfig.OPERATION_ADD_VALUE, luck.operation);
        assertEquals(MidnightThoughtsConfig.OPERATION_MULTIPLIED_BASE, armor.operation);
        assertEquals(MidnightThoughtsConfig.OPERATION_MULTIPLIED_TOTAL, toughness.operation);
        assertEquals(List.of(100f, -100f, 0.5f), List.of(armor.phase1, armor.phase2, armor.phase3),
                "a percent bonus is limited to the editor's 10000%");
        assertEquals(100f, toughness.phase1, "exactly 10000% is kept");
        assertEquals(5f, luck.phase1);
    }

    private static MidnightThoughtsConfig.AttributeBonus findBonus(
            MidnightThoughtsConfig.WellRestedLevel level, String id) {
        for (MidnightThoughtsConfig.AttributeBonus bonus : level.attributes) {
            if (id.equals(bonus.id)) return bonus;
        }
        throw new AssertionError("no attribute bonus for " + id);
    }

    @Test
    void everyValidThemeIsPreserved() throws IOException {
        for (String theme : new String[]{"classic", "magic", "tech", "vanilla"}) {
            writeConfig("{\"ui\":{\"theme\":\"" + theme + "\"}}");
            assertEquals(theme, MidnightThoughtsConfig.load().getUi().theme);
        }
    }

    @Test
    void missingSectionsAreRestoredWithDefaults() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":4000}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config.getWellRested());
        assertNotNull(config.getMvp());
        assertNotNull(config.getComfort());
        assertNotNull(config.getComfort().weights);
        assertNotNull(config.getServer());
        assertNotNull(config.getUi());
        assertEquals(4000, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertEquals(10, config.getMvp().minScoreRequired);
    }

    @Test
    void obsoleteKeysAreDroppedOnMigration() throws IOException {
        writeConfig("""
                {
                  "sleepOverlay": { "minSlideDisplayTimeMs": 4500, "legacySlideMode": "spooky" },
                  "removedSection": { "whatever": 1 },
                  "ui": { "theme": "tech", "oldThemeIndex": 3 }
                }
                """);

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();
        JsonObject onDisk = readConfig();

        assertEquals(4500, config.getSleepOverlay().minSlideDisplayTimeMs);
        assertEquals("tech", config.getUi().theme);
        assertFalse(onDisk.has("removedSection"), "obsolete section survived migration");
        assertFalse(onDisk.getAsJsonObject("sleepOverlay").has("legacySlideMode"),
                "obsolete key survived migration");
        assertFalse(onDisk.getAsJsonObject("ui").has("oldThemeIndex"),
                "obsolete key survived migration");
    }

    @Test
    void newKeysAppearAfterMigratingAnOldConfig() throws IOException {
        writeConfig("""
                {
                  "sleepOverlay": { "minSlideDisplayTimeMs": 4500, "maxSlideDisplayTimeMs": 7500 },
                  "ui": { "theme": "magic" }
                }
                """);

        MidnightThoughtsConfig.load();
        JsonObject onDisk = readConfig();
        JsonObject overlay = onDisk.getAsJsonObject("sleepOverlay");

        assertTrue(overlay.has("enableStarDust"), "new key missing after migration");
        assertTrue(overlay.has("enableSpaceObjects"), "new key missing after migration");
        assertTrue(overlay.has("showSlideProgress"), "new key missing after migration");
        assertTrue(onDisk.getAsJsonObject("ui").has("hideWellRestedHud"));
        assertTrue(onDisk.getAsJsonObject("ui").has("hideSleepingPlayersHud"));
        assertEquals(4500, overlay.get("minSlideDisplayTimeMs").getAsInt());
        assertEquals(7500, overlay.get("maxSlideDisplayTimeMs").getAsInt());
        assertEquals("magic", onDisk.getAsJsonObject("ui").get("theme").getAsString());
    }

    @Test
    void missingWellRestedLevelsAreRestored() throws IOException {
        writeConfig("{\"wellRested\":{\"enabled\":true,\"levels\":{\"level1\":{\"durationMinutes\":4}}}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(5, config.getWellRested().levels.size());
        assertEquals(4, config.getWellRested().getLevel(1).durationMinutes);
        for (int level = 1; level <= 5; level++) {
            assertNotNull(config.getWellRested().getLevel(level), "level" + level + " missing");
        }
    }

    @Test
    void nullWellRestedLevelMapIsRestored() throws IOException {
        writeConfig("{\"wellRested\":{\"enabled\":true,\"levels\":null}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(5, config.getWellRested().levels.size());
    }

    @Test
    void wellRestedLevelValuesAreClamped() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": {
                        "durationMinutes": 0,
                        "regenBonus": 55.0
                      }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);

        assertEquals(1, level.durationMinutes);
        assertEquals(1.0f, level.regenBonus);
    }

    @Test
    void bonusesWithoutAnIdAreDroppedAndEffectLevelsClamped() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": {
                        "attributes": [
                          { "operation": "add_value", "phase1": 1.0 },
                          null,
                          { "id": "minecraft:generic.luck", "phase1": -99999.0, "phase2": 1.0, "phase3": 99999.0 }
                        ],
                        "effects": [
                          { "phase1": 3 },
                          { "id": "minecraft:speed", "phase1": 999, "phase2": -5, "phase3": 256 },
                          null,
                          { "id": "minecraft:haste", "phase1": -7, "phase2": 300, "phase3": -9 }
                        ]
                      }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);
        assertEquals(1, level.attributes.size());
        MidnightThoughtsConfig.AttributeBonus luck = level.attributes.getFirst();
        assertEquals(List.of(-10000f, 1f, 10000f), List.of(luck.phase1, luck.phase2, luck.phase3));
        assertEquals(2, level.effects.size());
        MidnightThoughtsConfig.EffectBonus speed = level.effects.getFirst();
        assertEquals(List.of(255, -1, 255), List.of(speed.phase1, speed.phase2, speed.phase3));
        MidnightThoughtsConfig.EffectBonus haste = level.effects.get(1);
        assertEquals(List.of(-1, 255, -1), List.of(haste.phase1, haste.phase2, haste.phase3));
    }

    @Test
    void resettingASectionLeavesTheOthersAlone() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.defaults();
        config.getSleepOverlay().fadeInDurationMs = 999;
        config.getScoring().pointsPerMob = 77;
        config.getMvp().minScoreRequired = 99;
        config.getExperience().maxExperiencePerSleep = 50;
        config.getComfort().scanRadius = 9;
        config.getServer().suppressVanillaSleepMessages = false;
        config.getIntegrations().sereneSeasons = false;
        config.getWellRested().enabled = false;
        config.getUi().theme = "tech";
        config.getUi().showSummary = false;
        config.getPersonal().summaryScale = 3;

        config.resetSection("scoring");
        assertEquals(15, config.getScoring().pointsPerMob);
        assertEquals(10, config.getMvp().minScoreRequired);
        assertEquals(0, config.getExperience().maxExperiencePerSleep, "experience lives on the scoring tab");
        assertEquals(999, config.getSleepOverlay().fadeInDurationMs);

        config.resetSection("ui");
        assertEquals("classic", config.getUi().theme);
        assertTrue(config.getUi().showSummary, "the summary switch lives on the interface tab");
        assertEquals(3, config.getPersonal().summaryScale, "personal settings survive a shared reset");

        config.resetSection("personal");
        assertEquals(1, config.getPersonal().summaryScale);

        config.resetSection("nonsense");
        for (String section : List.of("sleepOverlay", "comfort", "server", "integrations", "wellRested")) {
            config.resetSection(section);
        }
        assertEquals(MidnightThoughtsConfig.defaults().toJson(), config.toJson());
    }

    @Test
    void starDustAndNightmareGlowAreSyncedApart() {
        MidnightThoughtsConfig local = MidnightThoughtsConfig.defaults();
        MidnightThoughtsConfig server = MidnightThoughtsConfig.defaults();
        server.getSleepOverlay().enableNightmareGlow = false;
        ServerConfigCache.apply(SyncConfigPacket.of(server));
        try {
            assertTrue(local.isEnableStarDust());
            assertFalse(local.isEnableNightmareGlow());
        } finally {
            ServerConfigCache.clear();
        }
    }

    @Test
    void syncedSettingsComeFromTheServerUntilCleared() {
        MidnightThoughtsConfig local = MidnightThoughtsConfig.defaults();
        MidnightThoughtsConfig server = MidnightThoughtsConfig.defaults();
        MidnightThoughtsConfig.SleepOverlaySettings o = server.getSleepOverlay();
        o.fadeInDurationMs = 101;
        o.fadeOutDurationMs = 102;
        o.overlayFadeInMs = 103;
        o.overlayFadeOutMs = 104;
        o.overlayOpacity = 0.11f;
        o.textOpacity = 0.12f;
        o.imageOpacity = 0.13f;
        o.specialSlideChance = 0.14f;
        o.enabled = !o.enabled;
        o.enableImage = !o.enableImage;
        server.getUi().showSummary = !server.getUi().showSummary;
        o.enableNightmareGlow = !o.enableNightmareGlow;
        server.getComfort().enabled = !server.getComfort().enabled;
        server.getUi().sleepingPlayersHudPosition = MidnightThoughtsConfig.HUD_POSITION_RIGHT;
        o.userContentReplaces = !o.userContentReplaces;
        o.hideChatWhenSleeping = !o.hideChatWhenSleeping;
        o.hideHudMessagesWhenSleeping = !o.hideHudMessagesWhenSleeping;
        o.textScale = 0.7f;
        o.imageScale = 0.8f;
        o.enableStarDust = !o.enableStarDust;
        o.enableSpaceObjects = !o.enableSpaceObjects;
        o.showSlideProgress = !o.showSlideProgress;
        server.getUi().wellRestedHudPosition = MidnightThoughtsConfig.HUD_POSITION_BAR;
        server.getUi().wellRestedHudStyle = MidnightThoughtsConfig.HUD_STYLE_AMBER;
        server.getUi().hideWellRestedHud = !server.getUi().hideWellRestedHud;
        server.getUi().hideSleepingPlayersHud = !server.getUi().hideSleepingPlayersHud;
        server.getIntegrations().sereneSeasons = !server.getIntegrations().sereneSeasons;
        server.getIntegrations().eclipticSeasons = !server.getIntegrations().eclipticSeasons;

        List<Object> expected = settings(server, true);
        List<Object> own = settings(local, false);
        assertEquals(expected, settings(server, false), "without a server every option comes from the own file");
        ServerConfigCache.apply(SyncConfigPacket.of(server));
        try {
            assertEquals(expected, settings(local, false));
        } finally {
            ServerConfigCache.clear();
        }
        assertEquals(own, settings(local, false));
    }

    private static List<Object> settings(MidnightThoughtsConfig config, boolean fields) {
        if (fields) {
            MidnightThoughtsConfig.SleepOverlaySettings o = config.getSleepOverlay();
            MidnightThoughtsConfig.UISettings ui = config.getUi();
            return List.of(ui.wellRestedHudPosition, ui.wellRestedHudStyle, o.fadeInDurationMs, o.fadeOutDurationMs, o.overlayFadeInMs,
                    o.overlayFadeOutMs, o.overlayOpacity, o.textOpacity, o.imageOpacity, o.specialSlideChance,
                    o.enabled, o.enableImage, ui.showSummary, o.userContentReplaces,
                    o.hideChatWhenSleeping, o.hideHudMessagesWhenSleeping, o.textScale, o.imageScale,
                    ui.hideWellRestedHud, ui.hideSleepingPlayersHud, o.enableStarDust, o.enableSpaceObjects,
                    config.getIntegrations().sereneSeasons, config.getIntegrations().eclipticSeasons, o.showSlideProgress,
                    o.enableNightmareGlow, ui.sleepingPlayersHudPosition, config.getComfort().enabled);
        }
        return List.of(config.getWellRestedHudPosition(), config.getWellRestedHudStyle(), config.getFadeInDurationMs(), config.getFadeOutDurationMs(),
                config.getOverlayFadeInMs(), config.getOverlayFadeOutMs(), config.getOverlayOpacity(),
                config.getTextOpacity(), config.getImageOpacity(), config.getSpecialSlideChance(),
                config.isEnableOverlay(), config.isEnableImage(), config.isEnableDailySummaryScreen(),
                config.isUserContentReplaces(), config.isHideChatWhenSleeping(), config.isHideHudMessagesWhenSleeping(),
                config.getOverlayTextScale(), config.getOverlayImageScale(), config.isHideWellRestedHud(),
                config.isHideSleepingPlayersHud(), config.isEnableStarDust(), config.isEnableSpaceObjects(),
                config.isSereneSeasonsIntegration(), config.isEclipticSeasonsIntegration(), config.isShowSlideProgress(),
                config.isEnableNightmareGlow(), config.getSleepingPlayersHudPosition(), config.isComfortEnabled());
    }

    private static final Object[][] RANGES = {
            {"sleepOverlay.minSlideDisplayTimeMs", 1000, 60000}, {"sleepOverlay.maxSlideDisplayTimeMs", 1000, 60000},
            {"sleepOverlay.fadeInDurationMs", 0, 1000}, {"sleepOverlay.fadeOutDurationMs", 0, 1000},
            {"sleepOverlay.overlayFadeInMs", 0, 1000}, {"sleepOverlay.overlayFadeOutMs", 0, 1000},
            {"sleepOverlay.overlayOpacity", 0.0, 1.0}, {"sleepOverlay.textOpacity", 0.0, 1.0},
            {"sleepOverlay.imageOpacity", 0.0, 1.0}, {"sleepOverlay.specialSlideChance", 0.0, 1.0},
            {"sleepOverlay.textScale", 0.5, 1.5}, {"sleepOverlay.imageScale", 0.5, 1.5},
            {"scoring.experience.experiencePerPoint", 0.0, 1.0}, {"scoring.experience.maxExperiencePerSleep", 0, 1000},
            {"scoring.pointsPerDistance100", 0, 50}, {"scoring.pointsPerBlock", 0, 50},
            {"scoring.pointsPerMob", 0, 100}, {"scoring.pointsPerJump10", 0, 50}, {"scoring.penaltyPerDeath", 0, 500},
            {"scoring.mvp.minScoreRequired", 0, 500}, {"scoring.mvp.wellRestedDurationMinutes", 1, 1440},
            {"comfort.scanRadius", 0, 8}, {"comfort.nightmareThreshold", -20, 20}, {"comfort.sleepBlockThreshold", -20, 20},
            {"comfort.weights.lighting", -10, 10}, {"comfort.weights.carpet", -10, 10},
            {"comfort.weights.furniture", -10, 10}, {"comfort.weights.decoration", -10, 10},
            {"comfort.weights.structure", -10, 10}, {"comfort.weights.macabre", -10, 10},
            {"comfort.weights.hostile", -10, 10}, {"comfort.weights.dark", -10, 10},
            {"wellRested.levels.level1.durationMinutes", 1, 1440}, {"wellRested.levels.level1.regenBonus", 0.0, 1.0},
            {"personal.summaryScale", 0, 4}
    };

    private static JsonObject parent(JsonObject root, String path) {
        String[] parts = path.split("\\.");
        JsonObject node = root;
        for (int i = 0; i < parts.length - 1; i++) node = node.getAsJsonObject(parts[i]);
        return node;
    }

    private static String leaf(String path) {
        return path.substring(path.lastIndexOf('.') + 1);
    }

    private static double shifted(Object bound, int direction) {
        return ((Number) bound).doubleValue() + direction;
    }

    private void assertEveryValue(int direction, int boundIndex) throws IOException {
        JsonObject root = GSON.fromJson(MidnightThoughtsConfig.defaults().toJson(), JsonObject.class);
        for (Object[] range : RANGES) {
            String path = (String) range[0];
            double value = shifted(range[boundIndex], direction);
            if (range[1] instanceof Integer) parent(root, path).addProperty(leaf(path), (long) value);
            else parent(root, path).addProperty(leaf(path), value);
        }
        writeConfig(GSON.toJson(root));
        JsonObject loaded = GSON.fromJson(MidnightThoughtsConfig.load().toJson(), JsonObject.class);
        for (Object[] range : RANGES) {
            String path = (String) range[0];
            double expected = ((Number) range[boundIndex]).doubleValue();
            assertEquals(expected, parent(loaded, path).get(leaf(path)).getAsDouble(), 1e-6, path);
        }
    }

    @Test
    void everyNumberBelowItsRangeIsRaisedToTheMinimum() throws IOException {
        assertEveryValue(-1, 1);
    }

    @Test
    void everyNumberAboveItsRangeIsLoweredToTheMaximum() throws IOException {
        assertEveryValue(1, 2);
    }

    @Test
    void everyNumberExactlyOnTheEdgeIsKept() throws IOException {
        assertEveryValue(0, 1);
        assertEveryValue(0, 2);
    }

    @Test
    void reloadAppliesEverySection() throws IOException {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.getInstance();
        JsonObject root = GSON.fromJson(MidnightThoughtsConfig.defaults().toJson(), JsonObject.class);
        root.getAsJsonObject("sleepOverlay").addProperty("fadeInDurationMs", 777);
        root.getAsJsonObject("wellRested").addProperty("enabled", false);
        root.getAsJsonObject("scoring").addProperty("pointsPerMob", 7);
        root.getAsJsonObject("scoring").getAsJsonObject("mvp").addProperty("minScoreRequired", 77);
        root.getAsJsonObject("scoring").getAsJsonObject("experience").addProperty("maxExperiencePerSleep", 9);
        root.getAsJsonObject("comfort").addProperty("scanRadius", 7);
        root.getAsJsonObject("server").addProperty("suppressVanillaSleepMessages", false);
        root.getAsJsonObject("ui").addProperty("theme", "magic");
        root.getAsJsonObject("personal").addProperty("summaryScale", 4);
        root.getAsJsonObject("integrations").addProperty("sereneSeasons", false);
        writeConfig(GSON.toJson(root));

        MidnightThoughtsConfig.reload();
        assertEquals(List.of(777, false, 7, 77, 9, 7, false, "magic", 4, false), List.of(
                config.getSleepOverlay().fadeInDurationMs, config.getWellRested().enabled, config.getScoring().pointsPerMob,
                config.getMvp().minScoreRequired, config.getExperience().maxExperiencePerSleep, config.getComfort().scanRadius,
                config.getServer().suppressVanillaSleepMessages, config.getUi().theme, config.getPersonal().summaryScale,
                config.getIntegrations().sereneSeasons),
                "the instance everyone holds must see every section of the new file");
        MidnightThoughtsConfig.recreate();
    }

    @Test
    void personalSettingsAreCopiedTogether() {
        MidnightThoughtsConfig from = MidnightThoughtsConfig.defaults();
        from.getPersonal().summaryScale = 3;
        from.getPersonal().showComfortTooltip = false;
        from.getUi().theme = "tech";
        MidnightThoughtsConfig to = MidnightThoughtsConfig.defaults();
        assertFalse(to.samePersonal(from));

        to.copyPersonal(from);

        assertTrue(to.samePersonal(from));
        assertEquals(List.of(3, false), List.of(to.getPersonal().summaryScale, to.getPersonal().showComfortTooltip));
        assertEquals("classic", to.getUi().theme, "only the personal section is copied");
        from.getPersonal().summaryScale = 4;
        assertEquals(3, to.getPersonal().summaryScale, "the copy must not share the section");
    }

    @Test
    void anEmptyAttributeListIsLeftAlone() throws IOException {
        writeConfig("""
                {
                  "wellRested": {
                    "levels": {
                      "level1": { "durationMinutes": 5, "attributes": [] }
                    }
                  }
                }
                """);

        MidnightThoughtsConfig.WellRestedLevel level = MidnightThoughtsConfig.load().getWellRested().getLevel(1);

        assertTrue(level.attributes.isEmpty(), "an explicitly emptied list must not be repopulated");
    }

    @Test
    void unknownLevelKeyFallsBackToLevelOne() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(config.getWellRested().getLevel(1).durationMinutes,
                config.getWellRested().getLevel(99).durationMinutes);
        assertEquals(config.getWellRested().getLevel(1).durationMinutes,
                config.getWellRested().getLevel(0).durationMinutes);
        assertEquals(config.getWellRested().getLevel(1).durationMinutes,
                config.getWellRested().getLevel(-1).durationMinutes);
    }

    @Test
    void comfortWeightsAreClamped() throws IOException {
        writeConfig("""
                {
                  "comfort": {
                    "nightmareThreshold": -5000,
                    "sleepBlockThreshold": 5000,
                    "weights": { "lighting": 99999, "macabre": -99999 }
                  }
                }
                """);

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertEquals(-20, config.getComfort().nightmareThreshold);
        assertEquals(20, config.getComfort().sleepBlockThreshold);
        assertEquals(10, config.getComfort().weights.lighting);
        assertEquals(-10, config.getComfort().weights.macabre);
    }

    @Test
    void validationIsIdempotent() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"overlayOpacity\":5.0,\"minSlideDisplayTimeMs\":-4}}");

        MidnightThoughtsConfig.load();
        String firstPass = Files.readString(configFile(), StandardCharsets.UTF_8);
        MidnightThoughtsConfig.load();
        String secondPass = Files.readString(configFile(), StandardCharsets.UTF_8);

        assertEquals(firstPass, secondPass, "validation is not stable across loads");
    }

    @Test
    void repeatedLoadAndSaveCyclesStayStable() throws IOException {
        String defaults = null;
        for (int i = 0; i < 500; i++) {
            MidnightThoughtsConfig config = MidnightThoughtsConfig.load();
            config.save();
            String current = Files.readString(configFile(), StandardCharsets.UTF_8);
            if (defaults == null) {
                defaults = current;
            } else {
                assertEquals(defaults, current, "config drifted on cycle " + i);
            }
        }
        assertFalse(Files.isRegularFile(brokenFile()), "a clean config was wrongly flagged as broken");
    }

    @Test
    void everyGarbageConfigStillYieldsAUsableConfig() throws IOException {
        String[] garbage = {
                "[]",
                "\"a string\"",
                "12345",
                "true",
                "{",
                "{}",
                "{\"sleepOverlay\":[]}",
                "{\"wellRested\":{\"levels\":[]}}",
                "{\"comfort\":{\"weights\":\"nope\"}}",
                "{\"ui\":{\"theme\":123}}"
        };

        for (String content : garbage) {
            Files.deleteIfExists(configFile());
            Files.deleteIfExists(brokenFile());
            writeConfig(content);

            MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

            assertNotNull(config, "load returned null for input: " + content);
            assertNotNull(config.getSleepOverlay(), "null overlay for input: " + content);
            assertNotNull(config.getWellRested(), "null wellRested for input: " + content);
            assertNotNull(config.getComfort().weights, "null weights for input: " + content);
            assertNotNull(config.getUi().theme, "null theme for input: " + content);
            assertTrue(config.getSleepOverlay().maxSlideDisplayTimeMs >= config.getSleepOverlay().minSlideDisplayTimeMs, "bad range for input: " + content);
        }
    }

    @Test
    void savingLeavesNoTemporaryFileBehind() throws IOException {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();
        for (int i = 0; i < 50; i++) {
            config.save();
        }

        try (var entries = Files.list(configFile().getParent())) {
            assertTrue(entries.noneMatch(path -> path.getFileName().toString().endsWith(".tmp")),
                    "an atomic write left a stray temporary file");
        }
    }

    @Test
    void savedConfigIsReadableAsJson() throws IOException {
        MidnightThoughtsConfig.load();

        JsonObject onDisk = readConfig();

        assertTrue(onDisk.has("sleepOverlay"));
        assertTrue(onDisk.has("wellRested"));
        assertTrue(onDisk.has("scoring"));
        assertTrue(onDisk.getAsJsonObject("scoring").has("mvp"));
        assertTrue(onDisk.getAsJsonObject("scoring").has("experience"));
        assertTrue(onDisk.has("comfort"));
        assertTrue(onDisk.has("server"));
        assertTrue(onDisk.has("ui"));
        assertTrue(onDisk.has("personal"));
        assertTrue(onDisk.has("integrations"));
        assertEquals(8, onDisk.keySet().size(), "unexpected top level keys: " + onDisk.keySet());
    }

    @Test
    void theScoringDefaultsStayTheSameAsTheyWereInsideMvp() {
        MidnightThoughtsConfig.ScoringSettings scoring = MidnightThoughtsConfig.defaults().getScoring();

        assertEquals(List.of(2, 3, 15, 1, 30), List.of(scoring.pointsPerDistance100, scoring.pointsPerBlock,
                scoring.pointsPerMob, scoring.pointsPerJump10, scoring.penaltyPerDeath));
    }

    @Test
    void sectionsWrittenAsNullFallBackToTheDefaults() throws IOException {
        JsonObject root = GSON.fromJson(MidnightThoughtsConfig.defaults().toJson(), JsonObject.class);
        writeConfig(root.keySet().stream().map(section -> "\"" + section + "\": null")
                .collect(Collectors.joining(", ", "{", "}")));

        assertEquals(MidnightThoughtsConfig.defaults().toJson(), MidnightThoughtsConfig.load().toJson());

        writeConfig("{\"comfort\": {\"weights\": null}, \"scoring\": {\"mvp\": null, \"experience\": null}}");
        assertEquals(MidnightThoughtsConfig.defaults().toJson(), MidnightThoughtsConfig.load().toJson());
    }

    @Test
    void sectionsMovedFromOlderVersionsAreSavedInTheirNewPlace() throws IOException {
        writeConfig("{\"mvp\":{\"pointsPerMob\":77,\"minScoreRequired\":42},\"experience\":{\"maxExperiencePerSleep\":5},"
                + "\"ui\":{\"summaryScale\":3}}");

        MidnightThoughtsConfig loaded = MidnightThoughtsConfig.load();

        assertEquals(List.of(77, 42, 5, 3), List.of(loaded.getScoring().pointsPerMob, loaded.getMvp().minScoreRequired,
                loaded.getExperience().maxExperiencePerSleep, loaded.getPersonal().summaryScale));
        JsonObject onDisk = readConfig();
        assertEquals(42, onDisk.getAsJsonObject("scoring").getAsJsonObject("mvp").get("minScoreRequired").getAsInt());
        assertEquals(3, onDisk.getAsJsonObject("personal").get("summaryScale").getAsInt());
        assertFalse(onDisk.has("mvp") || onDisk.has("experience") || onDisk.getAsJsonObject("ui").has("summaryScale"));
        assertEquals(loaded.toJson(), MidnightThoughtsConfig.load().toJson(), "a moved file must stay as it is");
    }

    @Test
    void experienceAndIntegrationsHaveDefaults() throws IOException {
        writeConfig("{\"sleepOverlay\":{\"minSlideDisplayTimeMs\":4000}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertTrue(config.getExperience().enabled);
        assertEquals(0.03f, config.getExperience().experiencePerPoint);
        assertEquals(0, config.getExperience().maxExperiencePerSleep);
        assertTrue(config.getIntegrations().sereneSeasons);
        assertTrue(config.getIntegrations().eclipticSeasons);
    }

    @Test
    void explicitNullExperienceAndIntegrationsAreRestored() throws IOException {
        writeConfig("{\"scoring\":{\"experience\":null},\"integrations\":null}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertNotNull(config.getExperience());
        assertNotNull(config.getIntegrations());
    }

    @Test
    void experiencePerPointIsClamped() throws IOException {
        writeConfig("{\"scoring\":{\"experience\":{\"enabled\":false,\"experiencePerPoint\":-3.0}}}");
        MidnightThoughtsConfig negative = MidnightThoughtsConfig.load();
        assertEquals(0f, negative.getExperience().experiencePerPoint);
        assertFalse(negative.getExperience().enabled);

        writeConfig("{\"scoring\":{\"experience\":{\"experiencePerPoint\":500.0,\"maxExperiencePerSleep\":-7}}}");
        assertEquals(0, MidnightThoughtsConfig.load().getExperience().maxExperiencePerSleep);
        assertEquals(MidnightThoughtsConfig.EXPERIENCE_PER_POINT_MAX,
                MidnightThoughtsConfig.load().getExperience().experiencePerPoint);
    }

    @Test
    void integrationSwitchesAreReadFromTheFile() throws IOException {
        writeConfig("{\"integrations\":{\"sereneSeasons\":false,\"eclipticSeasons\":true}}");

        MidnightThoughtsConfig config = MidnightThoughtsConfig.load();

        assertFalse(config.getIntegrations().sereneSeasons);
        assertTrue(config.getIntegrations().eclipticSeasons);
    }
}
