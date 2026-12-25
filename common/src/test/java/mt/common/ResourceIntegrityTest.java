package mt.common;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mt.client.ui.summary.SummaryConstants;
import mt.client.ui.summary.SummaryLayout;
import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceIntegrityTest {

    private static final Gson GSON = new Gson();

    private static final List<String> THEMES = List.of("classic", "magic", "tech", "vanilla");

    private static final List<String> THEMED_TEXTURES = List.of(
            "frame", "info", "clock",
            "achievement_badge", "tooltip", "button_left", "button_right", "sleeping_hud",
            "comfort_achieved", "comfort_locked");

    private static final List<String> BOOK_TEXTURES = List.of("underline");

    private static final List<String> PLANCHET_TEXTURES = List.of("badge", "days", "stats_table");

    private static final List<String> SHARED_TEXTURES = List.of(
            "overlay/nightmares/skull", "icon", "overlay/space/progress", "overlay/nightmares/progress",
            "config/button", "config/button_hover", "config/slide_area", "config/slider",
            "config/slider_hover", "config/field", "config/field_active", "config/field_hover",
            "config/page_slider", "config/page_slider_hover",
            "config/curseforge", "config/modrinth", "config/menu_title", "config/menu_config", "config/delete", "config/delete_hover",
            "config/control_button", "config/control_button_hover", "config/modal", "config/drop", "config/error", "config/tooltip");

    private static final List<String> HUD_TEXTURES = List.of(
            "well_rested", "mvp", "scale", "fill",
            "wr_first_level", "wr_second_level", "wr_third_level", "wr_fourth_level", "wr_fifth_level");

    private static final List<String> SPACE_TEXTURES = List.of(
            "blue_giant", "orange_dwarf", "quasi_star",
            "rounded_blue", "rounded_pink", "rounded_white",
            "blue", "orange", "white", "yellow", "red", "purple", "pink");

    private static final List<String> MOON_PHASES = List.of(
            "full_moon", "waning_gibbous", "last_quarter", "waning_crescent",
            "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous");

    private static final List<String> COMFORT_TAGS = List.of(
            "comfort_lighting", "comfort_carpet", "comfort_furniture", "comfort_decoration", "comfort_structure",
            "comfort_macabre", "comfort_hostile", "comfort_dark");

    private static Path projectDir() {
        String configured = System.getProperty("midnightthoughts.projectDir");
        return configured != null ? Paths.get(configured) : Paths.get("");
    }

    private static Path rootDir() {
        return projectDir().toAbsolutePath().getParent();
    }

    private static Path assets() {
        return projectDir().resolve(Paths.get("src", "main", "resources", "assets", "midnightthoughts"));
    }

    private static Path tagsDir() {
        return projectDir().resolve(Paths.get("src", "main", "resources", "data", "midnightthoughts", "tags", "block"));
    }

    private static List<String> tagValues(String tag) throws IOException {
        JsonObject root = GSON.fromJson(
                Files.readString(tagsDir().resolve(tag + ".json"), StandardCharsets.UTF_8), JsonObject.class);
        List<String> values = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("values")) {
            values.add(element.isJsonObject()
                    ? element.getAsJsonObject().get("id").getAsString()
                    : element.getAsString());
        }
        return values;
    }

    @Test
    void everyThemeShipsEveryTexture() {
        for (String theme : THEMES) {
            boolean book = SummaryLayout.View.of(theme) == SummaryLayout.View.BOOK;
            List<String> names = new ArrayList<>(THEMED_TEXTURES);
            names.addAll(book ? BOOK_TEXTURES : PLANCHET_TEXTURES);
            for (String name : names) {
                Path file = assets().resolve("textures/gui/" + theme + "/" + name + ".png");
                assertTrue(Files.isRegularFile(file), "missing texture " + file);
                assertTrue(file.toFile().length() > 0, "empty texture " + file);
            }
            for (String name : book ? PLANCHET_TEXTURES : BOOK_TEXTURES) {
                Path file = assets().resolve("textures/gui/" + theme + "/" + name + ".png");
                assertFalse(Files.exists(file), "texture the " + theme + " view never draws: " + file);
            }
        }
    }

    @Test
    void summaryTexturesMatchTheirView() throws IOException {
        for (String theme : THEMES) {
            boolean book = SummaryLayout.View.of(theme) == SummaryLayout.View.BOOK;
            assertSize(theme, "clock", book ? SummaryConstants.BOOK_CLOCK_TEXTURE_WIDTH
                    : SummaryConstants.PLANCHET_CLOCK_TEXTURE_WIDTH, SummaryConstants.CLOCK_TEXTURE_HEIGHT);
            if (book) {
                assertSize(theme, "underline", SummaryConstants.UNDERLINE_TEXTURE_WIDTH,
                        SummaryConstants.UNDERLINE_TEXTURE_HEIGHT);
            }
        }
    }

    private static void assertSize(String theme, String name, int width, int height) throws IOException {
        Path file = assets().resolve("textures/gui/" + theme + "/" + name + ".png");
        BufferedImage image = ImageIO.read(file.toFile());
        assertEquals(width + "x" + height, image.getWidth() + "x" + image.getHeight(), "size of " + file);
    }

    @Test
    void everySharedTextureExists() {
        for (String name : SHARED_TEXTURES) {
            Path file = assets().resolve("textures/gui/shared/" + name + ".png");
            assertTrue(Files.isRegularFile(file), "missing texture " + file);
        }
    }

    @Test
    void everyHudStyleShipsEveryTexture() throws IOException {
        for (String style : MidnightThoughtsConfig.HUD_STYLES) {
            for (String name : HUD_TEXTURES) {
                Path file = assets().resolve("textures/gui/shared/hud/" + style + "/" + name + ".png");
                assertTrue(Files.isRegularFile(file), "missing texture " + file);
                Path moonlight = assets().resolve("textures/gui/shared/hud/" + MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT + "/" + name + ".png");
                BufferedImage image = ImageIO.read(file.toFile());
                BufferedImage reference = ImageIO.read(moonlight.toFile());
                assertEquals(reference.getWidth() + "x" + reference.getHeight(), image.getWidth() + "x" + image.getHeight(), "size of " + file);
            }
        }
    }

    @Test
    void everyMoonPhaseTextureExists() {
        for (String phase : MOON_PHASES) {
            Path file = assets().resolve("textures/gui/shared/overlay/moon_phases/" + phase + ".png");
            assertTrue(Files.isRegularFile(file), "missing texture " + file);
        }
        assertEquals(8, MOON_PHASES.size(), "minecraft has exactly eight moon phases");
    }

    @Test
    void everySpaceTextureExists() {
        for (String name : SPACE_TEXTURES) {
            Path file = assets().resolve("textures/gui/shared/overlay/space/" + name + ".png");
            assertTrue(Files.isRegularFile(file), "missing texture " + file);
            assertTrue(file.toFile().length() > 0, "empty texture " + file);
        }
    }

    @Test
    void everyComfortTagExistsAndIsNotEmpty() throws IOException {
        for (String tag : COMFORT_TAGS) {
            Path file = tagsDir().resolve(tag + ".json");
            assertTrue(Files.isRegularFile(file), "missing tag " + file);
            assertFalse(tagValues(tag).isEmpty(), "tag " + tag + " is empty");
        }
    }

    @Test
    void comfortTagEntriesAreFullyQualified() throws IOException {
        for (String tag : COMFORT_TAGS) {
            for (String value : tagValues(tag)) {
                assertTrue(value.startsWith("#") || value.contains(":"),
                        "entry \"" + value + "\" in " + tag + " has no namespace");
            }
        }
    }

    @Test
    void noBlockAppearsTwiceInTheSameTag() throws IOException {
        for (String tag : COMFORT_TAGS) {
            Set<String> seen = new HashSet<>();
            for (String value : tagValues(tag)) {
                assertTrue(seen.add(value), "duplicate " + value + " in " + tag);
            }
        }
    }

    @Test
    void noBlockBelongsToTwoComfortCategories() throws IOException {
        Map<String, List<String>> owners = new HashMap<>();
        for (String tag : COMFORT_TAGS) {
            for (String value : tagValues(tag)) {
                owners.computeIfAbsent(value, key -> new ArrayList<>()).add(tag);
            }
        }

        List<String> conflicts = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : owners.entrySet()) {
            if (entry.getValue().size() > 1) {
                conflicts.add(entry.getKey() + " -> " + entry.getValue());
            }
        }

        assertTrue(conflicts.isEmpty(),
                "a block scoring in two comfort categories cancels itself out: " + conflicts);
    }

    @Test
    void oldTagNamesAreOptionalParts() throws IOException {
        for (String category : List.of("macabre", "hostile", "dark")) {
            String json = Files.readString(tagsDir().resolve("comfort_" + category + ".json"), StandardCharsets.UTF_8);
            JsonObject old = new JsonObject();
            old.addProperty("id", "#midnightthoughts:comfort_negative_" + category);
            old.addProperty("required", false);
            assertTrue(GSON.fromJson(json, JsonObject.class).getAsJsonArray("values").contains(old), category);
        }
    }

    @Test
    void theModVersionMatchesBothLoaderManifests() throws IOException {
        String properties = Files.readString(rootDir().resolve("gradle.properties"), StandardCharsets.UTF_8);
        String toml = Files.readString(
                rootDir().resolve(Paths.get("neoforge", "src", "main", "resources", "META-INF", "neoforge.mods.toml")),
                StandardCharsets.UTF_8);
        String fabricJson = Files.readString(
                rootDir().resolve(Paths.get("fabric", "src", "main", "resources", "fabric.mod.json")),
                StandardCharsets.UTF_8);

        String declared = properties.lines()
                .filter(line -> line.startsWith("mod_version="))
                .map(line -> line.substring("mod_version=".length()).trim())
                .findFirst()
                .orElseThrow();

        assertTrue(toml.contains("version = \"${mod_version}\""),
                "neoforge.mods.toml must take the version from gradle.properties, found a hardcoded one");
        assertTrue(fabricJson.contains("\"version\": \"${mod_version}\""),
                "fabric.mod.json must take the version from gradle.properties, found a hardcoded one");
        assertFalse(declared.isBlank(), "mod_version is missing from gradle.properties");
    }
}
