package mt.server;

import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AchievementLoaderTest {

    @TempDir
    static Path gameDir;

    private static String previousUserDir;

    @BeforeAll
    static void redirectGameDirectory() {
        previousUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", gameDir.toString());
    }

    @AfterAll
    static void restoreGameDirectory() {
        AchievementLoader.reload();
        System.setProperty("user.dir", previousUserDir);
    }

    private static List<AchievementDefinition> load(String entries) throws IOException {
        Path file = MidnightThoughtsConfig.getConfigDir().resolve("achievements.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"achievements\":[" + entries + "]}", StandardCharsets.UTF_8);
        return AchievementLoader.reload();
    }

    private static String entry(String id, String name, String tooltip) {
        return "{\"id\":\"" + id + "\",\"name\":" + name + (tooltip == null ? "" : ",\"tooltip\":" + tooltip) + "}";
    }

    private static String text(String value) {
        return "\"" + value + "\"";
    }

    private static List<String> ids(List<AchievementDefinition> achievements) {
        return achievements.stream().map(achievement -> achievement.id).toList();
    }

    @Test
    void textsAtTheEditorLimitsAreKept() throws IOException {
        List<AchievementDefinition> loaded = load(entry("x".repeat(AchievementDefinition.MAX_ID),
                text("n".repeat(AchievementDefinition.MAX_NAME)), text("t".repeat(AchievementDefinition.MAX_TOOLTIP))));

        assertEquals(1, loaded.size());
    }

    @Test
    void textsLongerThanTheEditorAllowsAreSkipped() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                entry("long_id_" + "x".repeat(AchievementDefinition.MAX_ID), text("Name"), null),
                entry("long_name", text("n".repeat(AchievementDefinition.MAX_NAME + 1)), null),
                entry("long_tooltip", text("Name"), text("t".repeat(AchievementDefinition.MAX_TOOLTIP + 1))),
                entry("fine", text("Name"), text("Fine"))));

        assertEquals(List.of("fine"), ids(loaded));
    }

    @Test
    void oneLanguageOverTheLimitSkipsTheAchievement() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                entry("russian_too_long", "{\"en_us\":\"Name\",\"ru_ru\":\"" + "я".repeat(AchievementDefinition.MAX_NAME + 1) + "\"}", null),
                entry("fine", text("Name"), null)));

        assertEquals(List.of("fine"), ids(loaded));
    }

    @Test
    void colorCodesAreRemovedAndDoNotCountTowardsTheLimit() throws IOException {
        String name = "§c" + "n".repeat(AchievementDefinition.MAX_NAME);

        AchievementDefinition loaded = load(entry("colored", text(name), text("§lBold §rplain"))).get(0);

        assertEquals("n".repeat(AchievementDefinition.MAX_NAME), loaded.name.get("en_us"));
        assertEquals("Bold plain", loaded.tooltip.get("en_us"));
    }

    @Test
    void aNameMadeOnlyOfColorCodesCountsAsEmpty() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                entry("only_codes", text("§c§l"), null),
                entry("fine", text("Name"), null)));

        assertEquals(List.of("fine"), ids(loaded));
    }

    @Test
    void idsFollowTheEditorFormat() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                entry("Upper_Case", text("Name"), null),
                entry("with-dash", text("Name"), null),
                entry("with space", text("Name"), null),
                entry("fine_2", text("Name"), null)));

        assertEquals(List.of("fine_2"), ids(loaded));
    }

    @Test
    void theFirstOfTwoEqualIdsIsKept() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                entry("twin", text("First"), null),
                entry("twin", text("Second"), null)));

        assertEquals(1, loaded.size());
        assertEquals("First", loaded.get(0).name.get("en_us"));
    }

    @Test
    void conditionsFollowTheEditorRules() throws IOException {
        List<AchievementDefinition> loaded = load(String.join(",",
                withConditions("upside_down", "\"jumpsMin\":10,\"jumpsMax\":5"),
                withConditions("negative", "\"deathsEq\":-1"),
                withConditions("too_big", "\"damageDealtMin\":" + (AchievementDefinition.MAX_VALUE + 1L)),
                withConditions("edges", "\"mobsKilledMin\":0,\"mobsKilledMax\":" + AchievementDefinition.MAX_VALUE),
                withConditions("equal_bounds", "\"blocksDestroyedMin\":7,\"blocksDestroyedMax\":7")));

        assertEquals(List.of("edges", "equal_bounds"), ids(loaded));
    }

    private static String withConditions(String id, String conditions) {
        return "{\"id\":\"" + id + "\",\"name\":\"Name\",\"conditions\":{" + conditions + "}}";
    }

    @Test
    void anAchievementWithoutATooltipStillLoads() throws IOException {
        AchievementDefinition loaded = load(entry("plain", text("Name"), null)).get(0);

        assertNull(loaded.tooltip);
    }
}
