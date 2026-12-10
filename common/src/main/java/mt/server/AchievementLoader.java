package mt.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import mt.common.AtomicFiles;
import mt.common.LocalizedText;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.ChatFormatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AchievementLoader {
    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static List<AchievementDefinition> cached;

    public static List<AchievementDefinition> load() {
        if (cached != null) return cached;

        Path file = getFilePath();

        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            LOGGER.warn("Failed to create achievements directory: {}", e.getMessage());
            cached = Collections.emptyList();
            return cached;
        }

        if (!Files.exists(file)) {
            writeEmpty(file);
        }

        try {
            String json = Files.readString(file);
            AchievementsFile parsed = GSON.fromJson(json, AchievementsFile.class);
            if (parsed != null && parsed.achievements() != null) {
                List<AchievementDefinition> kept = new ArrayList<>();
                Set<String> ids = new HashSet<>();
                for (AchievementDefinition achievement : parsed.achievements()) {
                    if (achievement == null) continue;
                    achievement.name = plain(achievement.name);
                    achievement.tooltip = plain(achievement.tooltip);
                    String reason = reason(achievement, ids);
                    if (reason != null) {
                        LOGGER.warn("Skipped achievement '{}' in achievements.json: {}", achievement.id, reason);
                        continue;
                    }
                    ids.add(achievement.id);
                    kept.add(achievement);
                }
                cached = List.copyOf(kept);
                LOGGER.info("Loaded {} custom achievements", cached.size());
                return cached;
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to load achievements: {}", e.getMessage());
        }

        cached = Collections.emptyList();
        return cached;
    }

    private static String reason(AchievementDefinition achievement, Set<String> ids) {
        AchievementDefinition.Problem problem = achievement.problem();
        if (problem == AchievementDefinition.Problem.ID) return "the id may only use a-z, 0-9 and _";
        if (ids.contains(achievement.id)) return "the id is already used by another achievement";
        if (problem == AchievementDefinition.Problem.NAME) return "the name is empty";
        if (problem == AchievementDefinition.Problem.RANGE) {
            return "a condition is below 0, above " + AchievementDefinition.MAX_VALUE + " or has a minimum above its maximum";
        }
        if (achievement.id.length() > AchievementDefinition.MAX_ID) {
            return "the id is longer than " + AchievementDefinition.MAX_ID + " characters";
        }
        if (longer(achievement.name, AchievementDefinition.MAX_NAME)) {
            return "the name is longer than " + AchievementDefinition.MAX_NAME + " characters";
        }
        if (longer(achievement.tooltip, AchievementDefinition.MAX_TOOLTIP)) {
            return "the description is longer than " + AchievementDefinition.MAX_TOOLTIP + " characters";
        }
        return null;
    }

    private static LocalizedText plain(LocalizedText text) {
        if (text == null) return null;
        Map<String, String> values = new LinkedHashMap<>();
        text.values().forEach((language, value) -> values.put(language, ChatFormatting.stripFormatting(value)));
        return LocalizedText.of(values);
    }

    private static boolean longer(LocalizedText text, int limit) {
        return text != null && text.values().values().stream().anyMatch(value -> value.length() > limit);
    }

    private static void writeEmpty(Path file) {
        try {
            String json = GSON.toJson(new AchievementsFile(List.of()));
            Files.writeString(file, json);
            LOGGER.info("Created achievements file at {}", file);
        } catch (IOException e) {
            LOGGER.warn("Failed to write achievements file: {}", e.getMessage());
        }
    }

    public static void save(List<AchievementDefinition> achievements) throws IOException {
        AtomicFiles.writeString(getFilePath(), GSON.toJson(new AchievementsFile(achievements)));
        cached = null;
    }

    private static Path getFilePath() {
        return MidnightThoughtsConfig.getConfigDir().resolve("achievements.json");
    }

    private record AchievementsFile(List<AchievementDefinition> achievements) {}

    public static List<AchievementDefinition> reload() {
        cached = null;
        return load();
    }
}