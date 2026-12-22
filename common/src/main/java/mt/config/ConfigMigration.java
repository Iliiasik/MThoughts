package mt.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

final class ConfigMigration {
    private static final List<Move> MOVES = List.of(
            new Move("sleepOverlay.enableOverlay", "sleepOverlay.enabled"),
            new Move("sleepOverlay.enableDailySummaryScreen", "ui.showSummary"),
            new Move("ui.summaryScale", "personal.summaryScale"),
            new Move("ui.showComfortTooltip", "personal.showComfortTooltip"),
            new Move("mvp.pointsPerDistance100", "scoring.pointsPerDistance100"),
            new Move("mvp.pointsPerBlock", "scoring.pointsPerBlock"),
            new Move("mvp.pointsPerMob", "scoring.pointsPerMob"),
            new Move("mvp.pointsPerJump10", "scoring.pointsPerJump10"),
            new Move("mvp.penaltyPerDeath", "scoring.penaltyPerDeath"),
            new Move("mvp.mvpWellRestedDurationMinutes", "mvp.wellRestedDurationMinutes"),
            new Move("mvp", "scoring.mvp"),
            new Move("experience", "scoring.experience"));

    private record Move(String from, String to) {}

    private ConfigMigration() {}

    static String upgrade(String text) {
        if (!(JsonParser.parseString(text) instanceof JsonObject root)) return text;
        splitNightmareGlow(root);
        for (Move move : MOVES) apply(root, move);
        return root.toString();
    }

    private static void splitNightmareGlow(JsonObject root) {
        if (!(root.get("sleepOverlay") instanceof JsonObject overlay)) return;
        JsonElement starDust = overlay.get("enableStarDust");
        if (starDust != null && !overlay.has("enableNightmareGlow")) overlay.add("enableNightmareGlow", starDust);
    }

    private static void apply(JsonObject root, Move move) {
        JsonObject source = section(root, move.from);
        JsonElement value = source == null ? null : source.remove(key(move.from));
        if (value == null) return;
        createSection(root, move.to);
        JsonObject target = section(root, move.to);
        if (target != null && !target.has(key(move.to))) target.add(key(move.to), value);
    }

    private static JsonObject section(JsonObject root, String path) {
        int dot = path.indexOf('.');
        if (dot < 0) return root;
        return root.get(path.substring(0, dot)) instanceof JsonObject section ? section : null;
    }

    private static void createSection(JsonObject root, String path) {
        String name = path.substring(0, path.indexOf('.'));
        JsonElement present = root.get(name);
        if (present == null || present.isJsonNull()) root.add(name, new JsonObject());
    }

    private static String key(String path) {
        return path.substring(path.indexOf('.') + 1);
    }
}
