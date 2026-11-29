package mt.client.service;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class UserContentLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");
    private static final Gson GSON = new GsonBuilder().create();

    private Map<String, List<UserSlide>> serverContent = null;

    public void applyServerContent(Map<String, List<UserSlide>> content) {
        this.serverContent = content;
        LOGGER.info("Received {} user content entries from server", content.size());
    }

    public void clearServerContent() {
        this.serverContent = null;
    }

    public List<UserSlide> loadEntries(String language, String category) {
        if (serverContent != null) {
            return serverContent.getOrDefault(language + ":" + category, Collections.emptyList());
        }

        Path file = getFilePath(language, category);
        if (!Files.exists(file)) return Collections.emptyList();

        try {
            String json = Files.readString(file);
            EntriesFile parsed = GSON.fromJson(json, EntriesFile.class);
            if (parsed != null && parsed.entries() != null) {
                return parsed.entries().stream()
                        .filter(e -> e != null && e.text() != null && !e.text().isBlank())
                        .map(e -> new UserSlide(e.text(), UserSlide.clampRarity(e.rarity() == null ? UserSlide.DEFAULT_RARITY : e.rarity())))
                        .toList();
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load user content {}/{}: {}", language, category, e.getMessage());
        }

        return Collections.emptyList();
    }

    private Path getFilePath(String language, String category) {
        return MidnightThoughtsConfig.getDreamsDir().resolve(language).resolve(category + ".json");
    }

    private record EntriesFile(List<Entry> entries) {}

    private record Entry(String text, Float rarity) {}
}