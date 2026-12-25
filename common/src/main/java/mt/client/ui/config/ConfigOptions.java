package mt.client.ui.config;

import mt.config.MidnightThoughtsConfig;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

final class ConfigOptions {
    static final String OPTION_PREFIX = "option.midnightthoughts.";
    private static final String TOOLTIP_SUFFIX = ".tooltip";

    static final String PERCENT_KEY = OPTION_PREFIX + "percent";
    private static final String SECONDS_KEY = OPTION_PREFIX + "seconds";
    private static final String MILLIS_KEY = OPTION_PREFIX + "milliseconds";
    private static final String MINUTES_KEY = OPTION_PREFIX + "minutes";
    private static final String BLOCKS_KEY = OPTION_PREFIX + "blocks";
    private static final String SCALE_KEY = OPTION_PREFIX + "scale";
    private static final String SUMMARY_SCALE_AUTO_KEY = OPTION_PREFIX + "summary_scale.auto";
    private static final String THEME_PREFIX = "midnightthoughts.theme.";
    private static final String HUD_POSITION_PREFIX = OPTION_PREFIX + "hud_position.";
    private static final String SLEEPING_HUD_POSITION_PREFIX = OPTION_PREFIX + "sleeping_hud_position.";
    private static final String HUD_STYLE_PREFIX = OPTION_PREFIX + "hud_style.";

    private static final float EXPERIENCE_STEPS = 100f;
    private static final int FADE_STEP_MS = 50;
    private static final int SLIDE_TIME_MIN = MidnightThoughtsConfig.SLIDE_TIME_MIN_MS / 1000;
    private static final int SLIDE_TIME_MAX = MidnightThoughtsConfig.SLIDE_TIME_MAX_MS / 1000;
    private static final int SCALE_MIN = Math.round(MidnightThoughtsConfig.OVERLAY_SCALE_MIN * 100f);
    private static final int SCALE_MAX = Math.round(MidnightThoughtsConfig.OVERLAY_SCALE_MAX * 100f);
    private static final int THRESHOLD = MidnightThoughtsConfig.COMFORT_THRESHOLD_LIMIT;
    private static final int WEIGHT = MidnightThoughtsConfig.COMFORT_WEIGHT_LIMIT;
    private static final String SHOW_KEY = OPTION_PREFIX + "show_overlay";

    private static final String SECTION_PREFIX = "screen.midnightthoughts.config.section.";

    private final ScrollPage page;
    private final boolean editable;
    private final Runnable changed;
    private final Runnable showOverlay;
    private BooleanSupplier enabled = () -> true;

    private ConfigOptions(ScrollPage page, boolean editable, Runnable changed, Runnable showOverlay) {
        this.page = page;
        this.editable = editable;
        this.changed = changed;
        this.showOverlay = showOverlay;
    }

    static void fill(ScrollPage page, ConfigTab tab, MidnightThoughtsConfig draft, boolean editable, Runnable changed,
            Runnable showOverlay) {
        ConfigOptions options = new ConfigOptions(page, editable, changed, showOverlay);
        switch (tab) {
            case OVERLAY -> options.overlay(draft.getSleepOverlay());
            case INTERFACE -> options.ui(draft.getUi());
            case SCORING -> options.scoring(draft.getScoring());
            case COMFORT -> options.comfort(draft.getComfort());
            case SERVER -> options.server(draft.getServer());
            case INTEGRATIONS -> options.integrations(draft.getIntegrations());
            case PERSONAL -> options.personal(draft.getPersonal());
            default -> {}
        }
    }

    private void overlay(MidnightThoughtsConfig.SleepOverlaySettings o) {
        flag("enable_overlay", o.enabled, value -> o.enabled = value);
        under(() -> o.enabled, () -> {
            section("image");
            flag("enable_image", o.enableImage, value -> o.enableImage = value);
            under(() -> o.enableImage, () -> {
                percent("image_opacity", 0, 100, o.imageOpacity, value -> o.imageOpacity = value);
                percent("image_scale", SCALE_MIN, SCALE_MAX, o.imageScale, value -> o.imageScale = value);
            });
            section("background");
            percent("overlay_opacity", 0, 100, o.overlayOpacity, value -> o.overlayOpacity = value);
            fade("overlay_fade_in", o.overlayFadeInMs, value -> o.overlayFadeInMs = value);
            fade("overlay_fade_out", o.overlayFadeOutMs, value -> o.overlayFadeOutMs = value);
            if (showOverlay != null) {
                StyledButton show = new StyledButton(0, 0, PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT,
                        Component.translatable(SHOW_KEY), b -> showOverlay.run());
                PageKit.option(page.block(PageKit.OPTION_HEIGHT, enabled), page.contentWidth(), name("overlay_fade_preview"),
                        Component.translatable(OPTION_PREFIX + "overlay_fade_preview" + TOOLTIP_SUFFIX), true, show);
            }
            section("ordinary_night");
            flag("enable_star_dust", o.enableStarDust, value -> o.enableStarDust = value);
            flag("enable_space_objects", o.enableSpaceObjects, value -> o.enableSpaceObjects = value);
            section("nightmares");
            flag("enable_nightmare_glow", o.enableNightmareGlow, value -> o.enableNightmareGlow = value);
            section("slides");
            flag("show_slide_progress", o.showSlideProgress, value -> o.showSlideProgress = value);
            flag("user_content_replaces", o.userContentReplaces, value -> o.userContentReplaces = value);
            number("min_slide_time", SECONDS_KEY, SLIDE_TIME_MIN, SLIDE_TIME_MAX, o.minSlideDisplayTimeMs / 1000,
                    value -> o.minSlideDisplayTimeMs = value * 1000);
            number("max_slide_time", SECONDS_KEY, SLIDE_TIME_MIN, SLIDE_TIME_MAX, o.maxSlideDisplayTimeMs / 1000,
                    value -> o.maxSlideDisplayTimeMs = value * 1000);
            fade("fade_in", o.fadeInDurationMs, value -> o.fadeInDurationMs = value);
            fade("fade_out", o.fadeOutDurationMs, value -> o.fadeOutDurationMs = value);
            section("text");
            percent("text_opacity", 0, 100, o.textOpacity, value -> o.textOpacity = value);
            percent("text_scale", SCALE_MIN, SCALE_MAX, o.textScale, value -> o.textScale = value);
            section("hud");
            flag("hide_chat_when_sleeping", o.hideChatWhenSleeping, value -> o.hideChatWhenSleeping = value);
            flag("hide_hud_messages", o.hideHudMessagesWhenSleeping, value -> o.hideHudMessagesWhenSleeping = value);
        });
    }

    private void ui(MidnightThoughtsConfig.UISettings ui) {
        choice("theme", MidnightThoughtsConfig.THEMES, THEME_PREFIX, ui.theme, value -> ui.theme = value);
        section("summary");
        flag("enable_daily_summary", ui.showSummary, value -> ui.showSummary = value);
        section("well_rested_hud");
        flag("hide_well_rested_hud", ui.hideWellRestedHud, value -> ui.hideWellRestedHud = value);
        under(() -> !ui.hideWellRestedHud, () -> {
            choice("hud_position", MidnightThoughtsConfig.HUD_POSITIONS, HUD_POSITION_PREFIX, ui.wellRestedHudPosition,
                    value -> ui.wellRestedHudPosition = value);
            choice("hud_style", MidnightThoughtsConfig.HUD_STYLES, HUD_STYLE_PREFIX, ui.wellRestedHudStyle,
                    value -> ui.wellRestedHudStyle = value);
        });
        section("sleeping_players_hud");
        flag("hide_sleeping_players_hud", ui.hideSleepingPlayersHud, value -> ui.hideSleepingPlayersHud = value);
        under(() -> !ui.hideSleepingPlayersHud, () -> choice("sleeping_hud_position",
                MidnightThoughtsConfig.SLEEPING_HUD_POSITIONS, SLEEPING_HUD_POSITION_PREFIX, ui.sleepingPlayersHudPosition,
                value -> ui.sleepingPlayersHudPosition = value));
    }

    private void personal(MidnightThoughtsConfig.PersonalSettings personal) {
        slider("summary_scale", MidnightThoughtsConfig.SUMMARY_SCALE_AUTO, MidnightThoughtsConfig.SUMMARY_SCALE_MAX,
                personal.summaryScale,
                value -> value == MidnightThoughtsConfig.SUMMARY_SCALE_AUTO
                        ? Component.translatable(SUMMARY_SCALE_AUTO_KEY)
                        : Component.translatable(SCALE_KEY, value),
                value -> personal.summaryScale = value);
        flag("show_comfort_tooltip", personal.showComfortTooltip, value -> personal.showComfortTooltip = value);
    }

    private void integrations(MidnightThoughtsConfig.IntegrationSettings integrations) {
        flag("serene_seasons_integration", integrations.sereneSeasons, value -> integrations.sereneSeasons = value);
        flag("ecliptic_seasons_integration", integrations.eclipticSeasons,
                value -> integrations.eclipticSeasons = value);
    }

    private void scoring(MidnightThoughtsConfig.ScoringSettings scoring) {
        MidnightThoughtsConfig.MvpSettings mvp = scoring.mvp;
        MidnightThoughtsConfig.ExperienceSettings experience = scoring.experience;
        under(() -> mvp.enabled || experience.enabled, () -> {
            section("scoring");
            number("points_distance", null, 0, MidnightThoughtsConfig.POINTS_MAX, scoring.pointsPerDistance100,
                    value -> scoring.pointsPerDistance100 = value);
            number("points_block", null, 0, MidnightThoughtsConfig.POINTS_MAX, scoring.pointsPerBlock,
                    value -> scoring.pointsPerBlock = value);
            number("points_mob", null, 0, MidnightThoughtsConfig.MOB_POINTS_MAX, scoring.pointsPerMob,
                    value -> scoring.pointsPerMob = value);
            number("points_jump", null, 0, MidnightThoughtsConfig.POINTS_MAX, scoring.pointsPerJump10,
                    value -> scoring.pointsPerJump10 = value);
            number("death_penalty", null, 0, MidnightThoughtsConfig.DEATH_PENALTY_MAX, scoring.penaltyPerDeath,
                    value -> scoring.penaltyPerDeath = value);
        });
        section("mvp");
        flag("mvp_enabled", mvp.enabled, value -> mvp.enabled = value);
        under(() -> mvp.enabled, () -> {
            number("mvp_min_score", null, 0, MidnightThoughtsConfig.MVP_MIN_SCORE_MAX, mvp.minScoreRequired,
                    value -> mvp.minScoreRequired = value);
            number("mvp_well_rested_duration", MINUTES_KEY, 1, MidnightThoughtsConfig.WELL_RESTED_DURATION_MAX,
                    mvp.wellRestedDurationMinutes, value -> mvp.wellRestedDurationMinutes = value);
        });
        section("experience");
        flag("experience_enabled", experience.enabled, value -> experience.enabled = value);
        under(() -> experience.enabled, () -> experience(experience));
    }

    private void experience(MidnightThoughtsConfig.ExperienceSettings experience) {
        slider("experience_per_point", 0, Math.round(MidnightThoughtsConfig.EXPERIENCE_PER_POINT_MAX * EXPERIENCE_STEPS),
                Math.round(experience.experiencePerPoint * EXPERIENCE_STEPS),
                value -> Component.literal(String.format(Locale.ROOT, "%.2f", value / EXPERIENCE_STEPS)),
                value -> experience.experiencePerPoint = value / EXPERIENCE_STEPS);
        String limitKey = OPTION_PREFIX + "max_experience";
        slider("max_experience", 0, MidnightThoughtsConfig.EXPERIENCE_LIMIT_MAX, experience.maxExperiencePerSleep,
                value -> value == 0 ? Component.translatable(limitKey + ".none") : Component.literal(String.valueOf(value)),
                value -> experience.maxExperiencePerSleep = value);
    }

    private void comfort(MidnightThoughtsConfig.ComfortSettings comfort) {
        MidnightThoughtsConfig.ComfortWeights w = comfort.weights;
        flag("comfort_enabled", comfort.enabled, value -> comfort.enabled = value);
        under(() -> comfort.enabled, () -> {
            number("comfort_scan_radius", BLOCKS_KEY, 0, MidnightThoughtsConfig.COMFORT_RADIUS_MAX, comfort.scanRadius,
                    value -> comfort.scanRadius = value);
            section("nightmares");
            flag("nightmare_enabled", comfort.nightmareEnabled, value -> comfort.nightmareEnabled = value);
            under(() -> comfort.nightmareEnabled, () -> number("nightmare_threshold", null, -THRESHOLD, THRESHOLD,
                    comfort.nightmareThreshold, value -> comfort.nightmareThreshold = value));
            section("sleep_block");
            flag("sleep_block_enabled", comfort.sleepBlockEnabled, value -> comfort.sleepBlockEnabled = value);
            under(() -> comfort.sleepBlockEnabled, () -> number("sleep_block_threshold", null, -THRESHOLD, THRESHOLD,
                    comfort.sleepBlockThreshold, value -> comfort.sleepBlockThreshold = value));
            section("weights");
            number("weight_lighting", null, -WEIGHT, WEIGHT, w.lighting, value -> w.lighting = value);
            number("weight_carpet", null, -WEIGHT, WEIGHT, w.carpet, value -> w.carpet = value);
            number("weight_furniture", null, -WEIGHT, WEIGHT, w.furniture, value -> w.furniture = value);
            number("weight_decoration", null, -WEIGHT, WEIGHT, w.decoration, value -> w.decoration = value);
            number("weight_structure", null, -WEIGHT, WEIGHT, w.structure, value -> w.structure = value);
            number("weight_macabre", null, -WEIGHT, WEIGHT, w.macabre, value -> w.macabre = value);
            number("weight_hostile", null, -WEIGHT, WEIGHT, w.hostile, value -> w.hostile = value);
            number("weight_dark", null, -WEIGHT, WEIGHT, w.dark, value -> w.dark = value);
        });
    }

    private void server(MidnightThoughtsConfig.ServerSettings server) {
        flag("reset_phantom_timer", server.resetPhantomTimerForNonSleepers,
                value -> server.resetPhantomTimerForNonSleepers = value);
        flag("suppress_vanilla_messages", server.suppressVanillaSleepMessages,
                value -> server.suppressVanillaSleepMessages = value);
    }

    private void flag(String name, boolean current, Consumer<Boolean> setter) {
        Component title = name(name);
        add(name, new ToggleButton(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT, title, current, setter, changed));
    }

    private void number(String name, String unitKey, int min, int max, int current, IntConsumer setter) {
        slider(name, min, max, current,
                value -> unitKey == null ? Component.literal(String.valueOf(value)) : Component.translatable(unitKey, value),
                setter);
    }

    private void fade(String name, int currentMs, IntConsumer setter) {
        int steps = MidnightThoughtsConfig.FADE_MAX_MS / FADE_STEP_MS;
        slider(name, 0, steps, Mth.clamp(Math.round(currentMs / (float) FADE_STEP_MS), 0, steps),
                value -> Component.translatable(MILLIS_KEY, value * FADE_STEP_MS),
                value -> setter.accept(value * FADE_STEP_MS));
    }

    private void percent(String name, int min, int max, float current, ConfigView.FloatSetter setter) {
        slider(name, min, max, Math.round(current * 100f),
                value -> Component.translatable(PERCENT_KEY, value),
                value -> setter.set(value / 100f));
    }

    private void slider(String name, int min, int max, int current, IntFunction<Component> label, IntConsumer setter) {
        add(name, new ValueSlider(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT, name(name),
                min, max, current, label, setter, changed));
    }

    private void choice(String name, List<String> values, String valuePrefix, String current, Consumer<String> setter) {
        add(name, new CycleSelector<>(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT, name(name), values,
                values.contains(current) ? current : values.getFirst(),
                value -> Component.translatable(valuePrefix + value), setter, changed));
    }

    private void under(BooleanSupplier gate, Runnable rows) {
        BooleanSupplier outer = enabled;
        enabled = () -> outer.getAsBoolean() && gate.getAsBoolean();
        rows.run();
        enabled = outer;
    }

    private void section(String key) {
        int height = page.isEmpty() ? PageKit.FIRST_SECTION_HEIGHT : PageKit.SECTION_HEIGHT;
        PageKit.section(page.block(height, enabled), Component.translatable(SECTION_PREFIX + key));
    }

    private void add(String name, AbstractWidget control) {
        control.active = editable;
        ScrollPage.Block block = page.block(PageKit.OPTION_HEIGHT, enabled);
        PageKit.option(block, page.contentWidth(), name(name),
                Component.translatable(OPTION_PREFIX + name + TOOLTIP_SUFFIX), true, control);
    }

    private static Component name(String name) {
        return Component.translatable(OPTION_PREFIX + name);
    }
}
