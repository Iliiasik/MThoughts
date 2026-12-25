package mt.config;

import mt.MTConstants;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MidnightThoughtsConfigValidation {
    private static final Logger LOGGER = MTConstants.LOGGER;

    private static final Map<String, String> OPERATION_ALIASES = Map.of(
            "addition", MidnightThoughtsConfig.OPERATION_ADD_VALUE,
            "multiply_base", MidnightThoughtsConfig.OPERATION_MULTIPLIED_BASE,
            "multiply_total", MidnightThoughtsConfig.OPERATION_MULTIPLIED_TOTAL);

    private static final String CLAMPED_TO_MINIMUM = "Config value {} was {}, clamped to minimum {}";
    private static final String CLAMPED_TO_MAXIMUM = "Config value {} was {}, clamped to maximum {}";
    private static final String NOT_A_NUMBER = "Config value {} was not a valid number, reset to {}";

    private MidnightThoughtsConfigValidation() {}

    public static boolean isValidTheme(String theme) {
        return theme != null && MidnightThoughtsConfig.THEMES.contains(theme);
    }

    public static boolean isValidHudPosition(String position) {
        return position != null && MidnightThoughtsConfig.HUD_POSITIONS.contains(position);
    }

    public static boolean isValidSleepingHudPosition(String position) {
        return position != null && MidnightThoughtsConfig.SLEEPING_HUD_POSITIONS.contains(position);
    }

    public static boolean isValidHudStyle(String style) {
        return style != null && MidnightThoughtsConfig.HUD_STYLES.contains(style);
    }

    public static void apply(MidnightThoughtsConfig config) {
        validateSleepOverlay(config.getSleepOverlay());
        validateWellRested(config.getWellRested());
        validateScoring(config.getScoring());
        validateMvp(config.getMvp());
        validateExperience(config.getExperience());
        validateComfort(config.getComfort());
        validateUi(config.getUi());
        validatePersonal(config.getPersonal());
    }

    private static <T extends Comparable<T>> T clamp(T value, T min, T max, String field) {
        if (value.compareTo(min) < 0) {
            LOGGER.warn(CLAMPED_TO_MINIMUM, field, value, min);
            return min;
        }
        if (value.compareTo(max) > 0) {
            LOGGER.warn(CLAMPED_TO_MAXIMUM, field, value, max);
            return max;
        }
        return value;
    }

    private static int clampInt(int value, int min, int max, String field) {
        return clamp(value, min, max, field);
    }

    private static float clampFloat(float value, float min, float max, float fallback, String field) {
        if (!Float.isFinite(value)) {
            LOGGER.warn(NOT_A_NUMBER, field, fallback);
            return fallback;
        }
        return clamp(value, min, max, field);
    }

    private static void validateExperience(MidnightThoughtsConfig.ExperienceSettings experience) {
        experience.experiencePerPoint = clampFloat(experience.experiencePerPoint,
                0f, MidnightThoughtsConfig.EXPERIENCE_PER_POINT_MAX, 0.03f, "scoring.experience.experiencePerPoint");
        experience.maxExperiencePerSleep = clampInt(experience.maxExperiencePerSleep,
                0, MidnightThoughtsConfig.EXPERIENCE_LIMIT_MAX, "scoring.experience.maxExperiencePerSleep");
    }

    private static void validateSleepOverlay(MidnightThoughtsConfig.SleepOverlaySettings o) {
        o.minSlideDisplayTimeMs = clampInt(o.minSlideDisplayTimeMs, MidnightThoughtsConfig.SLIDE_TIME_MIN_MS,
                MidnightThoughtsConfig.SLIDE_TIME_MAX_MS, "sleepOverlay.minSlideDisplayTimeMs");
        o.maxSlideDisplayTimeMs = clampInt(o.maxSlideDisplayTimeMs, MidnightThoughtsConfig.SLIDE_TIME_MIN_MS,
                MidnightThoughtsConfig.SLIDE_TIME_MAX_MS, "sleepOverlay.maxSlideDisplayTimeMs");
        if (o.maxSlideDisplayTimeMs < o.minSlideDisplayTimeMs) {
            LOGGER.warn("Config value sleepOverlay.maxSlideDisplayTimeMs was below the minimum, raised to {}", o.minSlideDisplayTimeMs);
            o.maxSlideDisplayTimeMs = o.minSlideDisplayTimeMs;
        }
        o.fadeInDurationMs = clampInt(o.fadeInDurationMs, 0, MidnightThoughtsConfig.FADE_MAX_MS, "sleepOverlay.fadeInDurationMs");
        o.fadeOutDurationMs = clampInt(o.fadeOutDurationMs, 0, MidnightThoughtsConfig.FADE_MAX_MS, "sleepOverlay.fadeOutDurationMs");
        o.overlayFadeInMs = clampInt(o.overlayFadeInMs, 0, MidnightThoughtsConfig.FADE_MAX_MS, "sleepOverlay.overlayFadeInMs");
        o.overlayFadeOutMs = clampInt(o.overlayFadeOutMs, 0, MidnightThoughtsConfig.FADE_MAX_MS, "sleepOverlay.overlayFadeOutMs");
        o.overlayOpacity = clampFloat(o.overlayOpacity, 0f, 1f, 0.4f, "sleepOverlay.overlayOpacity");
        o.textOpacity = clampFloat(o.textOpacity, 0f, 1f, 1.0f, "sleepOverlay.textOpacity");
        o.imageOpacity = clampFloat(o.imageOpacity, 0f, 1f, 0.6f, "sleepOverlay.imageOpacity");
        o.specialSlideChance = clampFloat(o.specialSlideChance, 0f, 1f, 0.05f, "sleepOverlay.specialSlideChance");
        o.textScale = clampFloat(o.textScale, MidnightThoughtsConfig.OVERLAY_SCALE_MIN,
                MidnightThoughtsConfig.OVERLAY_SCALE_MAX, 1.0f, "sleepOverlay.textScale");
        o.imageScale = clampFloat(o.imageScale, MidnightThoughtsConfig.OVERLAY_SCALE_MIN,
                MidnightThoughtsConfig.OVERLAY_SCALE_MAX, 1.0f, "sleepOverlay.imageScale");
    }

    private static void validateWellRested(MidnightThoughtsConfig.WellRestedSettings wellRested) {
        if (wellRested.levels == null) {
            LOGGER.warn("Config section wellRested.levels was missing, restored to defaults");
            wellRested.levels = new MidnightThoughtsConfig.WellRestedSettings().levels;
        }
        Map<String, MidnightThoughtsConfig.WellRestedLevel> defaults =
                new MidnightThoughtsConfig.WellRestedSettings().levels;
        for (int i = 1; i <= 5; i++) {
            String key = "level" + i;
            MidnightThoughtsConfig.WellRestedLevel level = wellRested.levels.get(key);
            if (level == null) {
                LOGGER.warn("Config entry wellRested.levels.{} was missing, restored to default", key);
                wellRested.levels.put(key, defaults.get(key));
                continue;
            }
            if (level.attributes == null) {
                MidnightThoughtsConfig.WellRestedLevel fallback = defaults.get(key);
                level.attributes = fallback != null ? fallback.attributes : new ArrayList<>();
                LOGGER.warn("Config entry wellRested.levels.{} had no attribute list, filled with defaults", key);
            }
            validateLevel(level, key);
        }
    }

    private static void validateLevel(MidnightThoughtsConfig.WellRestedLevel l, String key) {
        String p = "wellRested.levels." + key + ".";
        l.durationMinutes = clampInt(l.durationMinutes, 1, MidnightThoughtsConfig.WELL_RESTED_DURATION_MAX, p + "durationMinutes");
        l.regenBonus = clampFloat(l.regenBonus, 0f, 1f, 0f, p + "regenBonus");
        l.attributes = validateAttributeBonuses(l.attributes, p);
        l.effects = validateEffectBonuses(l.effects, p);
    }

    private static List<MidnightThoughtsConfig.AttributeBonus> validateAttributeBonuses(
            List<MidnightThoughtsConfig.AttributeBonus> bonuses, String p) {
        List<MidnightThoughtsConfig.AttributeBonus> result = new ArrayList<>();
        if (bonuses == null) return result;
        for (MidnightThoughtsConfig.AttributeBonus bonus : bonuses) {
            if (bonus == null || bonus.id == null || bonus.id.isBlank()) {
                LOGGER.warn("Config entry {}attributes had no id and was dropped", p);
                continue;
            }
            String operation = bonus.operation == null ? "" : bonus.operation.trim().toLowerCase(Locale.ROOT);
            operation = OPERATION_ALIASES.getOrDefault(operation, operation);
            if (!MidnightThoughtsConfig.OPERATIONS.contains(operation)) {
                LOGGER.warn("Config value {}attributes[{}].operation was '{}', reset to 'add_value'",
                        p, bonus.id, bonus.operation);
                operation = MidnightThoughtsConfig.OPERATION_ADD_VALUE;
            }
            bonus.operation = operation;
            String field = p + "attributes[" + bonus.id + "].";
            float limit = MidnightThoughtsConfig.attributeBonusLimit(operation);
            bonus.phase1 = clampFloat(bonus.phase1, -limit, limit, 0f, field + "phase1");
            bonus.phase2 = clampFloat(bonus.phase2, -limit, limit, 0f, field + "phase2");
            bonus.phase3 = clampFloat(bonus.phase3, -limit, limit, 0f, field + "phase3");
            result.add(bonus);
        }
        return result;
    }

    private static List<MidnightThoughtsConfig.EffectBonus> validateEffectBonuses(
            List<MidnightThoughtsConfig.EffectBonus> bonuses, String p) {
        List<MidnightThoughtsConfig.EffectBonus> result = new ArrayList<>();
        if (bonuses == null) return result;
        for (MidnightThoughtsConfig.EffectBonus bonus : bonuses) {
            if (bonus == null || bonus.id == null || bonus.id.isBlank()) {
                LOGGER.warn("Config entry {}effects had no id and was dropped", p);
                continue;
            }
            String field = p + "effects[" + bonus.id + "].";
            bonus.phase1 = clampInt(bonus.phase1, -1, MidnightThoughtsConfig.EFFECT_AMPLIFIER_MAX, field + "phase1");
            bonus.phase2 = clampInt(bonus.phase2, -1, MidnightThoughtsConfig.EFFECT_AMPLIFIER_MAX, field + "phase2");
            bonus.phase3 = clampInt(bonus.phase3, -1, MidnightThoughtsConfig.EFFECT_AMPLIFIER_MAX, field + "phase3");
            result.add(bonus);
        }
        return result;
    }

    private static void validateScoring(MidnightThoughtsConfig.ScoringSettings scoring) {
        scoring.pointsPerDistance100 = clampInt(scoring.pointsPerDistance100, 0, MidnightThoughtsConfig.POINTS_MAX, "scoring.pointsPerDistance100");
        scoring.pointsPerBlock = clampInt(scoring.pointsPerBlock, 0, MidnightThoughtsConfig.POINTS_MAX, "scoring.pointsPerBlock");
        scoring.pointsPerMob = clampInt(scoring.pointsPerMob, 0, MidnightThoughtsConfig.MOB_POINTS_MAX, "scoring.pointsPerMob");
        scoring.pointsPerJump10 = clampInt(scoring.pointsPerJump10, 0, MidnightThoughtsConfig.POINTS_MAX, "scoring.pointsPerJump10");
        scoring.penaltyPerDeath = clampInt(scoring.penaltyPerDeath, 0, MidnightThoughtsConfig.DEATH_PENALTY_MAX, "scoring.penaltyPerDeath");
    }

    private static void validateMvp(MidnightThoughtsConfig.MvpSettings mvp) {
        mvp.minScoreRequired = clampInt(mvp.minScoreRequired, 0, MidnightThoughtsConfig.MVP_MIN_SCORE_MAX, "scoring.mvp.minScoreRequired");
        mvp.wellRestedDurationMinutes = clampInt(mvp.wellRestedDurationMinutes, 1,
                MidnightThoughtsConfig.WELL_RESTED_DURATION_MAX, "scoring.mvp.wellRestedDurationMinutes");
    }

    private static void validateComfort(MidnightThoughtsConfig.ComfortSettings comfort) {
        comfort.scanRadius = clampInt(comfort.scanRadius, 0, MidnightThoughtsConfig.COMFORT_RADIUS_MAX, "comfort.scanRadius");
        int threshold = MidnightThoughtsConfig.COMFORT_THRESHOLD_LIMIT;
        comfort.nightmareThreshold = clampInt(comfort.nightmareThreshold, -threshold, threshold, "comfort.nightmareThreshold");
        comfort.sleepBlockThreshold = clampInt(comfort.sleepBlockThreshold, -threshold, threshold, "comfort.sleepBlockThreshold");
        int limit = MidnightThoughtsConfig.COMFORT_WEIGHT_LIMIT;
        MidnightThoughtsConfig.ComfortWeights w = comfort.weights;
        w.lighting = clampInt(w.lighting, -limit, limit, "comfort.weights.lighting");
        w.carpet = clampInt(w.carpet, -limit, limit, "comfort.weights.carpet");
        w.furniture = clampInt(w.furniture, -limit, limit, "comfort.weights.furniture");
        w.decoration = clampInt(w.decoration, -limit, limit, "comfort.weights.decoration");
        w.structure = clampInt(w.structure, -limit, limit, "comfort.weights.structure");
        w.macabre = clampInt(w.macabre, -limit, limit, "comfort.weights.macabre");
        w.hostile = clampInt(w.hostile, -limit, limit, "comfort.weights.hostile");
        w.dark = clampInt(w.dark, -limit, limit, "comfort.weights.dark");
    }

    private static void validateUi(MidnightThoughtsConfig.UISettings ui) {
        if (!isValidTheme(ui.theme)) {
            LOGGER.warn("Config value ui.theme was '{}', reset to 'classic'", ui.theme);
            ui.theme = "classic";
        }
        if (!isValidHudPosition(ui.wellRestedHudPosition)) {
            LOGGER.warn("Config value ui.wellRestedHudPosition was '{}', reset to '{}'",
                    ui.wellRestedHudPosition, MidnightThoughtsConfig.HUD_POSITION_LEFT);
            ui.wellRestedHudPosition = MidnightThoughtsConfig.HUD_POSITION_LEFT;
        }
        if (!isValidSleepingHudPosition(ui.sleepingPlayersHudPosition)) {
            LOGGER.warn("Config value ui.sleepingPlayersHudPosition was '{}', reset to '{}'",
                    ui.sleepingPlayersHudPosition, MidnightThoughtsConfig.HUD_POSITION_LEFT);
            ui.sleepingPlayersHudPosition = MidnightThoughtsConfig.HUD_POSITION_LEFT;
        }
        if (!isValidHudStyle(ui.wellRestedHudStyle)) {
            LOGGER.warn("Config value ui.wellRestedHudStyle was '{}', reset to '{}'",
                    ui.wellRestedHudStyle, MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT);
            ui.wellRestedHudStyle = MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT;
        }
    }

    private static void validatePersonal(MidnightThoughtsConfig.PersonalSettings personal) {
        personal.summaryScale = clampInt(personal.summaryScale, MidnightThoughtsConfig.SUMMARY_SCALE_AUTO,
                MidnightThoughtsConfig.SUMMARY_SCALE_MAX, "personal.summaryScale");
    }
}
