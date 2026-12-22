package mt.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

final class ConfigMigration {
    private static final List<String> POINTS = List.of("pointsPerDistance100", "pointsPerBlock", "pointsPerMob",
            "pointsPerJump10", "penaltyPerDeath");

    private ConfigMigration() {}

    static String upgrade(String text) {
        if (!(JsonParser.parseString(text) instanceof JsonObject root)) return text;
        if (root.get("mvp") instanceof JsonObject mvp) {
            rename(mvp, "mvpWellRestedDurationMinutes", "wellRestedDurationMinutes");
            movePoints(root, mvp);
        }
        if (root.get("sleepOverlay") instanceof JsonObject overlay) {
            rename(overlay, "enableOverlay", "enabled");
            splitOverlay(root, overlay);
        }
        return root.toString();
    }

    private static void rename(JsonObject section, String from, String to) {
        JsonElement value = section.remove(from);
        if (value != null && !section.has(to)) section.add(to, value);
    }

    private static void movePoints(JsonObject root, JsonObject mvp) {
        JsonObject scoring = new JsonObject();
        for (String key : POINTS) {
            JsonElement points = mvp.remove(key);
            if (points != null) scoring.add(key, points);
        }
        if (!scoring.isEmpty() && !root.has("scoring")) root.add("scoring", scoring);
    }

    private static void splitOverlay(JsonObject root, JsonObject overlay) {
        JsonElement summary = overlay.remove("enableDailySummaryScreen");
        if (summary != null && !root.has("summary")) {
            JsonObject section = new JsonObject();
            section.add("enabled", summary);
            root.add("summary", section);
        }

        JsonElement starDust = overlay.get("enableStarDust");
        if (starDust != null && !overlay.has("enableNightmareGlow")) {
            overlay.add("enableNightmareGlow", starDust);
        }
    }
}
