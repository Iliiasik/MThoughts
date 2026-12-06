package mt.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mt.common.AtomicFiles;
import mt.common.SupportedLanguages;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.UserContentPacket;
import net.minecraft.ChatFormatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UserContentInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");

    public static final List<String> CATEGORIES = List.of("facts", "lore", "nightmares", "special", "surreal");
    private static final List<String> ALL_LANGUAGES = SupportedLanguages.codes();
    private static final String EMPTY_CONTENT = "{\n  \"entries\": []\n}\n";

    public static final int MAX_ENTRY_LENGTH = 4096;
    public static final int MAX_PAYLOAD_BYTES = 512 * 1024;

    private static final Gson WRITER = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static UserContentPacket cachedPacket;

    public static void writeDefaultFiles() {
        for (String language : ALL_LANGUAGES) {
            Path dir = MidnightThoughtsConfig.getDreamsDir().resolve(language);
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                LOGGER.warn("Failed to create dreams directory {}: {}", dir, e.getMessage());
                continue;
            }
            for (String category : CATEGORIES) {
                Path file = dir.resolve(category + ".json");
                if (!Files.exists(file)) {
                    try {
                        Files.writeString(file, EMPTY_CONTENT);
                        LOGGER.info("Created content file at {}", file);
                    } catch (IOException e) {
                        LOGGER.warn("Failed to write file {}: {}", file, e.getMessage());
                    }
                }
            }
        }
    }

    public static Map<String, Map<String, List<UserSlide>>> readAll() {
        Map<String, Map<String, List<UserSlide>>> all = new LinkedHashMap<>();
        for (String language : ALL_LANGUAGES) {
            Map<String, List<UserSlide>> categories = new LinkedHashMap<>();
            for (String category : CATEGORIES) categories.put(category, readEntries(language, category));
            all.put(language, categories);
        }
        return all;
    }

    public static void writeAll(Map<String, Map<String, List<UserSlide>>> slides) throws IOException {
        for (String language : ALL_LANGUAGES) {
            Map<String, List<UserSlide>> categories = slides.get(language);
            if (categories == null) continue;
            for (String category : CATEGORIES) {
                List<UserSlide> entries = categories.get(category);
                if (entries == null) continue;
                JsonArray array = new JsonArray();
                for (UserSlide slide : entries) {
                    String text = slide == null || slide.text() == null ? null : ChatFormatting.stripFormatting(slide.text());
                    if (text == null || text.isBlank() || text.length() > MAX_ENTRY_LENGTH) continue;
                    JsonObject entry = new JsonObject();
                    entry.addProperty("text", text);
                    float rarity = UserSlide.clampRarity(slide.rarity());
                    if (rarity != UserSlide.DEFAULT_RARITY) entry.addProperty("rarity", rarity);
                    array.add(entry);
                }
                JsonObject root = new JsonObject();
                root.add("entries", array);
                Path file = MidnightThoughtsConfig.getDreamsDir().resolve(language).resolve(category + ".json");
                String json = WRITER.toJson(root);
                if (sameContent(file, json)) continue;
                Files.createDirectories(file.getParent());
                AtomicFiles.writeString(file, json);
            }
        }
        invalidateCache();
    }

    private static boolean sameContent(Path file, String json) {
        if (!Files.isRegularFile(file)) return false;
        try {
            return WRITER.toJson(JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))).equals(json);
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    public static UserContentPacket buildPacket() {
        if (cachedPacket == null) {
            Map<String, List<UserSlide>> content = collectContent();
            cachedPacket = new UserContentPacket(content);
            int entries = content.values().stream().mapToInt(List::size).sum();
            if (entries > 0) {
                LOGGER.info("Prepared {} user content entries across {} categories", entries, content.size());
            }
        }
        return cachedPacket;
    }

    public static void invalidateCache() {
        cachedPacket = null;
    }

    private static Map<String, List<UserSlide>> collectContent() {
        Map<String, List<UserSlide>> content = new HashMap<>();
        int remaining = MAX_PAYLOAD_BYTES;

        for (String language : ALL_LANGUAGES) {
            for (String category : CATEGORIES) {
                List<UserSlide> entries = readEntries(language, category);
                if (entries.isEmpty()) continue;

                String key = language + ":" + category;
                remaining -= utf8Length(key);
                List<UserSlide> accepted = new ArrayList<>(entries.size());

                for (UserSlide entry : entries) {
                    int size = utf8Length(entry.text()) + Float.BYTES;
                    if (size > remaining) {
                        if (!accepted.isEmpty()) content.put(key, accepted);
                        LOGGER.warn("User content exceeds the {} KB budget and was truncated at {}/{}, "
                                        + "trim the files in config/midnightthoughts/dreams",
                                MAX_PAYLOAD_BYTES / 1024, language, category);
                        return content;
                    }
                    remaining -= size;
                    accepted.add(entry);
                }

                content.put(key, accepted);
            }
        }
        return content;
    }

    private static List<UserSlide> readEntries(String language, String category) {
        Path file = MidnightThoughtsConfig.getDreamsDir().resolve(language).resolve(category + ".json");
        if (!Files.exists(file)) return List.of();
        try {
            String json = Files.readString(file);
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
            if (!obj.has("entries")) return List.of();
            List<UserSlide> result = new ArrayList<>();
            int skipped = 0;
            for (JsonElement el : obj.getAsJsonArray("entries")) {
                if (!el.isJsonObject()) continue;
                JsonObject entry = el.getAsJsonObject();
                if (!entry.has("text")) continue;
                String text = ChatFormatting.stripFormatting(entry.get("text").getAsString());
                if (text == null || text.isBlank()) continue;
                if (text.length() > MAX_ENTRY_LENGTH) {
                    skipped++;
                    continue;
                }
                float rarity = entry.has("rarity") && entry.get("rarity").isJsonPrimitive()
                        ? entry.get("rarity").getAsFloat() : UserSlide.DEFAULT_RARITY;
                result.add(new UserSlide(text, UserSlide.clampRarity(rarity)));
            }
            if (skipped > 0) {
                LOGGER.warn("Skipped {} entries longer than {} characters in dreams/{}/{}.json",
                        skipped, MAX_ENTRY_LENGTH, language, category);
            }
            return result;
        } catch (Exception e) {
            LOGGER.warn("Failed to read entries {}/{}: {}", language, category, e.getMessage());
            return List.of();
        }
    }

    private static int utf8Length(String text) {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }
}
