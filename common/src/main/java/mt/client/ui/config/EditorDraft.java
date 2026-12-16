package mt.client.ui.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import mt.common.EditorData;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.server.AchievementDefinition;
import mt.server.AchievementLoader;
import mt.server.UserContentInitializer;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class EditorDraft {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Type SLIDES = new TypeToken<LinkedHashMap<String, LinkedHashMap<String, ArrayList<UserSlide>>>>() {}.getType();
    private static final Type ACHIEVEMENTS = new TypeToken<ArrayList<AchievementDefinition>>() {}.getType();

    MidnightThoughtsConfig config;
    final Map<String, Map<String, List<UserSlide>>> slides;
    final List<AchievementDefinition> achievements;
    boolean backup;
    private boolean touched;

    private String savedConfig;
    private String savedSlides;
    private String savedAchievements;

    private EditorDraft(MidnightThoughtsConfig config, Map<String, Map<String, List<UserSlide>>> slides,
            List<AchievementDefinition> achievements) {
        this.config = config.copy();
        this.slides = GSON.fromJson(GSON.toJson(slides), SLIDES);
        this.achievements = GSON.fromJson(GSON.toJson(achievements), ACHIEVEMENTS);
        markSaved();
    }

    static EditorDraft local() {
        return new EditorDraft(MidnightThoughtsConfig.getInstance(), UserContentInitializer.readAll(),
                AchievementLoader.reload());
    }

    static EditorDraft of(EditorData data) {
        return new EditorDraft(data.config, data.slides, data.achievements);
    }

    Snapshot snapshot() {
        return new Snapshot(config.toJson(), slidesJson(), GSON.toJson(achievements));
    }

    void markSaved() {
        remember(snapshot());
        touched = false;
    }

    void markSaved(Snapshot snapshot) {
        remember(snapshot);
        touched = dirty();
    }

    private void remember(Snapshot snapshot) {
        savedConfig = snapshot.config();
        savedSlides = snapshot.slides();
        savedAchievements = snapshot.achievements();
        backup = false;
    }

    void touch() {
        touched = true;
    }

    boolean touched() {
        return touched;
    }

    MidnightThoughtsConfig savedConfig() {
        return MidnightThoughtsConfig.fromJson(savedConfig);
    }

    boolean configDirty() {
        return !config.toJson().equals(savedConfig);
    }

    boolean slidesDirty() {
        return !slidesJson().equals(savedSlides);
    }

    private String slidesJson() {
        Map<String, Map<String, List<UserSlide>>> kept = new LinkedHashMap<>();
        slides.forEach((language, categories) -> categories.forEach((category, entries) -> {
            if (!entries.isEmpty()) kept.computeIfAbsent(language, key -> new LinkedHashMap<>()).put(category, entries);
        }));
        return GSON.toJson(kept);
    }

    boolean achievementsDirty() {
        return !GSON.toJson(achievements).equals(savedAchievements);
    }

    boolean dirty() {
        return configDirty() || slidesDirty() || achievementsDirty();
    }

    EditorData whole() {
        EditorData data = new EditorData();
        data.config = config;
        data.slides = slides;
        data.achievements = achievements;
        return data;
    }

    EditorData changes(boolean includeConfig) {
        EditorData data = new EditorData();
        if (includeConfig) data.config = config;
        if (slidesDirty()) data.slides = slides;
        if (achievementsDirty()) data.achievements = achievements;
        data.backup = backup;
        return data;
    }

    List<UserSlide> slides(String language, String category) {
        return slides.computeIfAbsent(language, key -> new LinkedHashMap<>())
                .computeIfAbsent(category, key -> new ArrayList<>());
    }

    record Snapshot(String config, String slides, String achievements) {}
}
