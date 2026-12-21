package mt.common;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import mt.config.MidnightThoughtsConfig;
import mt.server.AchievementDefinition;

import java.util.List;
import java.util.Map;

public final class EditorData {
    private static final Gson GSON = new GsonBuilder().create();

    public MidnightThoughtsConfig config;
    public Map<String, Map<String, List<UserSlide>>> slides;
    public List<AchievementDefinition> achievements;
    public boolean backup;

    public String toJson() {
        return GSON.toJson(this);
    }

    public static EditorData fromJson(String json) {
        try {
            return GSON.fromJson(json, EditorData.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
