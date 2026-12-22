package mt.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import mt.MTConstants;
import mt.cache.ServerConfigCache;
import mt.common.AtomicFiles;
import mt.network.packet.SyncConfigPacket;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class MidnightThoughtsConfig {
    public static final String HUD_POSITION_LEFT = "left";
    public static final String HUD_POSITION_BAR = "bar";
    public static final String HUD_POSITION_RIGHT = "right";
    public static final List<String> HUD_POSITIONS = List.of(HUD_POSITION_LEFT, HUD_POSITION_BAR, HUD_POSITION_RIGHT);
    public static final List<String> SLEEPING_HUD_POSITIONS = List.of(HUD_POSITION_LEFT, HUD_POSITION_RIGHT);
    public static final String HUD_STYLE_MOONLIGHT = "moonlight";
    public static final String HUD_STYLE_AMBER = "amber";
    public static final List<String> HUD_STYLES = List.of(HUD_STYLE_MOONLIGHT, HUD_STYLE_AMBER);
    public static final List<String> THEMES = List.of("vanilla", "magic", "classic", "tech");
    public static final int SUMMARY_SCALE_AUTO = 0;
    public static final int SUMMARY_SCALE_MAX = 4;

    public static final float EXPERIENCE_PER_POINT_MAX = 1.0f;
    public static final int EXPERIENCE_LIMIT_MAX = 1000;
    public static final int EXPERIENCE_UNLIMITED = 1_000_000;
    public static final int FADE_MAX_MS = 1000;
    public static final int SLIDE_TIME_MIN_MS = 1000;
    public static final int SLIDE_TIME_MAX_MS = 60000;
    public static final float OVERLAY_SCALE_MIN = 0.5f;
    public static final float OVERLAY_SCALE_MAX = 1.5f;
    public static final int MVP_MIN_SCORE_MAX = 500;
    public static final int POINTS_MAX = 50;
    public static final int MOB_POINTS_MAX = 100;
    public static final int DEATH_PENALTY_MAX = 500;
    public static final int WELL_RESTED_DURATION_MAX = 1440;
    public static final float ATTRIBUTE_BONUS_MAX = 10000f;
    public static final int EFFECT_AMPLIFIER_MAX = 255;
    public static final int COMFORT_RADIUS_MAX = 8;
    public static final int COMFORT_THRESHOLD_LIMIT = 20;
    public static final int COMFORT_WEIGHT_LIMIT = 10;

    public static final String ATTRIBUTE_MOVEMENT_SPEED = "minecraft:generic.movement_speed";
    public static final String ATTRIBUTE_ATTACK_DAMAGE = "minecraft:generic.attack_damage";
    public static final String ATTRIBUTE_ATTACK_SPEED = "minecraft:generic.attack_speed";
    public static final String ATTRIBUTE_MAX_HEALTH = "minecraft:generic.max_health";
    public static final String ATTRIBUTE_BLOCK_BREAK_SPEED = "minecraft:player.block_break_speed";

    public static final String OPERATION_ADD_VALUE = "add_value";
    public static final String OPERATION_MULTIPLIED_BASE = "add_multiplied_base";
    public static final String OPERATION_MULTIPLIED_TOTAL = "add_multiplied_total";
    public static final List<String> OPERATIONS = List.of(OPERATION_ADD_VALUE, OPERATION_MULTIPLIED_BASE, OPERATION_MULTIPLIED_TOTAL);

    private static final String BROKEN_CONFIG_FILE = "midnightthoughts.json.broken";
    private static final String BACKUP_CONFIG_FILE = "midnightthoughts.json.backup";

    private static final Logger LOGGER = MTConstants.LOGGER;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static MidnightThoughtsConfig instance;

    private SleepOverlaySettings sleepOverlay = new SleepOverlaySettings();
    private SummarySettings summary = new SummarySettings();
    private WellRestedSettings wellRested = new WellRestedSettings();
    private ScoringSettings scoring = new ScoringSettings();
    private MvpSettings mvp = new MvpSettings();
    private ExperienceSettings experience = new ExperienceSettings();
    private ComfortSettings comfort = new ComfortSettings();
    private ServerSettings server = new ServerSettings();
    private UISettings ui = new UISettings();
    private IntegrationSettings integrations = new IntegrationSettings();

    private MidnightThoughtsConfig() {}

    public static MidnightThoughtsConfig getInstance() {
        if (instance == null) instance = load();
        return instance;
    }

    public static MidnightThoughtsConfig load() {
        Path configPath = getConfigPath();
        if (Files.exists(configPath)) {
            MidnightThoughtsConfig config = null;
            String stored = null;
            try {
                String text = Files.readString(configPath);
                config = GSON.fromJson(ConfigMigration.upgrade(text), MidnightThoughtsConfig.class);
                stored = GSON.toJson(JsonParser.parseString(text));
            } catch (IOException e) {
                LOGGER.error("Failed to read configuration: {}", e.getMessage());
                backupBrokenConfig(configPath);
            } catch (RuntimeException e) {
                LOGGER.error("Configuration is malformed and will be regenerated: {}", e.getMessage());
                backupBrokenConfig(configPath);
            }
            if (config != null) {
                config.validate();
                if (!GSON.toJson(config).equals(stored)) config.save();
                return config;
            }
        }
        MidnightThoughtsConfig config = new MidnightThoughtsConfig();
        config.save();
        return config;
    }

    private static Path moveToBackup(Path configPath, String fileName) throws IOException {
        Path backup = configPath.resolveSibling(fileName);
        Files.move(configPath, backup, StandardCopyOption.REPLACE_EXISTING);
        LOGGER.warn("Previous configuration saved as {}", backup.getFileName());
        return backup;
    }

    private static void backupBrokenConfig(Path configPath) {
        try {
            moveToBackup(configPath, BROKEN_CONFIG_FILE);
        } catch (IOException e) {
            LOGGER.error("Failed to back up broken configuration: {}", e.getMessage());
        }
    }

    public static String recreate() {
        Path configPath = getConfigPath();
        String backupName = null;
        if (Files.exists(configPath)) {
            try {
                backupName = moveToBackup(configPath, BACKUP_CONFIG_FILE).getFileName().toString();
            } catch (IOException e) {
                LOGGER.error("Failed to back up the configuration before recreating it: {}", e.getMessage());
                return null;
            }
        }
        MidnightThoughtsConfig fresh = new MidnightThoughtsConfig();
        fresh.save();
        adopt(fresh);
        return backupName == null ? "" : backupName;
    }

    public static void reload() {
        adopt(load());
    }

    public void resetSection(String section) {
        switch (section) {
            case "sleepOverlay" -> sleepOverlay = new SleepOverlaySettings();
            case "scoring" -> {
                scoring = new ScoringSettings();
                mvp = new MvpSettings();
                experience = new ExperienceSettings();
            }
            case "comfort" -> comfort = new ComfortSettings();
            case "server" -> server = new ServerSettings();
            case "integrations" -> integrations = new IntegrationSettings();
            case "wellRested" -> wellRested = new WellRestedSettings();
            case "ui" -> {
                UISettings fresh = new UISettings();
                fresh.copyPersonal(ui);
                ui = fresh;
                summary = new SummarySettings();
            }
            case "personal" -> ui.copyPersonal(new UISettings());
            default -> {}
        }
    }

    public static MidnightThoughtsConfig defaults() {
        return new MidnightThoughtsConfig();
    }

    public static void backupCurrent() {
        Path configPath = getConfigPath();
        if (!Files.exists(configPath)) return;
        try {
            Files.copy(configPath, configPath.resolveSibling(BACKUP_CONFIG_FILE), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.error("Failed to back up the configuration before a reset: {}", e.getMessage());
        }
    }

    public static MidnightThoughtsConfig fromJson(String json) {
        try {
            return GSON.fromJson(json, MidnightThoughtsConfig.class);
        } catch (RuntimeException exception) {
            return null;
        }
    }

    public MidnightThoughtsConfig copy() {
        return GSON.fromJson(GSON.toJson(this), MidnightThoughtsConfig.class);
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static void applyEdited(MidnightThoughtsConfig edited) {
        MidnightThoughtsConfig fresh = edited.copy();
        fresh.validate();
        adopt(fresh);
        getInstance().save();
    }

    private static void adopt(MidnightThoughtsConfig fresh) {
        if (instance == null) {
            instance = fresh;
            return;
        }
        instance.sleepOverlay = fresh.sleepOverlay;
        instance.summary = fresh.summary;
        instance.wellRested = fresh.wellRested;
        instance.scoring = fresh.scoring;
        instance.mvp = fresh.mvp;
        instance.experience = fresh.experience;
        instance.comfort = fresh.comfort;
        instance.server = fresh.server;
        instance.ui = fresh.ui;
        instance.integrations = fresh.integrations;
    }

    public void save() {
        Path configPath = getConfigPath();
        try {
            AtomicFiles.writeString(configPath, GSON.toJson(this));
        } catch (IOException e) {
            LOGGER.error("Failed to save configuration: {}", e.getMessage());
        }
    }

    private void validate() {
        if (sleepOverlay == null) sleepOverlay = new SleepOverlaySettings();
        if (summary == null) summary = new SummarySettings();
        if (wellRested == null) wellRested = new WellRestedSettings();
        if (scoring == null) scoring = new ScoringSettings();
        if (mvp == null) mvp = new MvpSettings();
        if (experience == null) experience = new ExperienceSettings();
        if (comfort == null) comfort = new ComfortSettings();
        if (comfort.weights == null) comfort.weights = new ComfortWeights();
        if (server == null) server = new ServerSettings();
        if (ui == null) ui = new UISettings();
        if (integrations == null) integrations = new IntegrationSettings();

        MidnightThoughtsConfigValidation.apply(this);
    }

    public static Path getConfigDir() {
        return Paths.get(System.getProperty("user.dir"), "config", "midnightthoughts");
    }

    public static Path getDreamsDir() {
        return getConfigDir().resolve("dreams");
    }

    private static Path getConfigPath() {
        return getConfigDir().resolve("midnightthoughts.json");
    }

    public SleepOverlaySettings getSleepOverlay() { return sleepOverlay; }
    public SummarySettings getSummary() { return summary; }
    public WellRestedSettings getWellRested() { return wellRested; }
    public ScoringSettings getScoring() { return scoring; }
    public MvpSettings getMvp() { return mvp; }
    public ExperienceSettings getExperience() { return experience; }
    public ComfortSettings getComfort() { return comfort; }
    public ServerSettings getServer() { return server; }
    public UISettings getUi() { return ui; }
    public IntegrationSettings getIntegrations() { return integrations; }

    public String getWellRestedHudPosition() {
        return synced(SyncConfigPacket::wellRestedHudPosition, ui.wellRestedHudPosition);
    }

    public String getWellRestedHudStyle() {
        return synced(SyncConfigPacket::wellRestedHudStyle, ui.wellRestedHudStyle);
    }

    public String getSleepingPlayersHudPosition() {
        return synced(SyncConfigPacket::sleepingPlayersHudPosition, ui.sleepingPlayersHudPosition);
    }

    public boolean isComfortEnabled() {
        return synced(SyncConfigPacket::comfortEnabled, comfort.enabled);
    }

    public int getFadeInDurationMs() {
        return synced(SyncConfigPacket::fadeInDurationMs, sleepOverlay.fadeInDurationMs);
    }

    public int getFadeOutDurationMs() {
        return synced(SyncConfigPacket::fadeOutDurationMs, sleepOverlay.fadeOutDurationMs);
    }

    public int getOverlayFadeInMs() {
        return synced(SyncConfigPacket::overlayFadeInMs, sleepOverlay.overlayFadeInMs);
    }

    public int getOverlayFadeOutMs() {
        return synced(SyncConfigPacket::overlayFadeOutMs, sleepOverlay.overlayFadeOutMs);
    }

    public float getOverlayOpacity() {
        return synced(SyncConfigPacket::overlayOpacity, sleepOverlay.overlayOpacity);
    }

    public float getTextOpacity() {
        return synced(SyncConfigPacket::textOpacity, sleepOverlay.textOpacity);
    }

    public float getImageOpacity() {
        return synced(SyncConfigPacket::imageOpacity, sleepOverlay.imageOpacity);
    }

    public float getSpecialSlideChance() {
        return synced(SyncConfigPacket::specialSlideChance, sleepOverlay.specialSlideChance);
    }

    public boolean isEnableOverlay() {
        return synced(SyncConfigPacket::enableOverlay, sleepOverlay.enabled);
    }

    public boolean isEnableImage() {
        return synced(SyncConfigPacket::enableImage, sleepOverlay.enableImage);
    }

    public boolean isEnableDailySummaryScreen() {
        return synced(SyncConfigPacket::enableDailySummaryScreen, summary.enabled);
    }

    public boolean isUserContentReplaces() {
        return synced(SyncConfigPacket::userContentReplaces, sleepOverlay.userContentReplaces);
    }

    public boolean isHideChatWhenSleeping() {
        return synced(SyncConfigPacket::hideChatWhenSleeping, sleepOverlay.hideChatWhenSleeping);
    }

    public boolean isHideHudMessagesWhenSleeping() {
        return synced(SyncConfigPacket::hideHudMessagesWhenSleeping, sleepOverlay.hideHudMessagesWhenSleeping);
    }

    public float getOverlayTextScale() {
        return synced(SyncConfigPacket::overlayTextScale, sleepOverlay.textScale);
    }

    public float getOverlayImageScale() {
        return synced(SyncConfigPacket::overlayImageScale, sleepOverlay.imageScale);
    }

    public boolean isHideWellRestedHud() {
        return synced(SyncConfigPacket::hideWellRestedHud, ui.hideWellRestedHud);
    }

    public boolean isHideSleepingPlayersHud() {
        return synced(SyncConfigPacket::hideSleepingPlayersHud, ui.hideSleepingPlayersHud);
    }

    public boolean isEnableStarDust() {
        return synced(SyncConfigPacket::enableStarDust, sleepOverlay.enableStarDust);
    }

    public boolean isEnableNightmareGlow() {
        return synced(SyncConfigPacket::enableNightmareGlow, sleepOverlay.enableNightmareGlow);
    }

    public boolean isEnableSpaceObjects() {
        return synced(SyncConfigPacket::enableSpaceObjects, sleepOverlay.enableSpaceObjects);
    }

    public boolean isSereneSeasonsIntegration() {
        return synced(SyncConfigPacket::sereneSeasonsIntegration, integrations.sereneSeasons);
    }

    public boolean isEclipticSeasonsIntegration() {
        return synced(SyncConfigPacket::eclipticSeasonsIntegration, integrations.eclipticSeasons);
    }

    public boolean isShowSlideProgress() {
        return synced(SyncConfigPacket::showSlideProgress, sleepOverlay.showSlideProgress);
    }

    public int getSlideDisplayTime(float length) {
        int min = synced(SyncConfigPacket::minSlideDisplayTimeMs, sleepOverlay.minSlideDisplayTimeMs);
        int max = synced(SyncConfigPacket::maxSlideDisplayTimeMs, sleepOverlay.maxSlideDisplayTimeMs);
        if (min >= max) return min;
        return min + Math.round((max - min) * Math.clamp(length, 0.0f, 1.0f));
    }

    private static <T> T synced(Function<SyncConfigPacket, T> fromServer, T local) {
        SyncConfigPacket server = ServerConfigCache.get();
        return server != null ? fromServer.apply(server) : local;
    }

    public static class SleepOverlaySettings {
        public boolean enabled = true;
        public int minSlideDisplayTimeMs = 6000;
        public int maxSlideDisplayTimeMs = 8000;
        public int fadeInDurationMs = 300;
        public int fadeOutDurationMs = 300;
        public int overlayFadeInMs = 300;
        public int overlayFadeOutMs = 200;
        public float overlayOpacity = 0.4f;
        public float textOpacity = 1.0f;
        public float imageOpacity = 0.6f;
        public float specialSlideChance = 0.05f;
        public boolean enableStarDust = true;
        public boolean enableNightmareGlow = true;
        public boolean enableSpaceObjects = true;
        public boolean showSlideProgress = true;
        public boolean enableImage = true;
        public boolean userContentReplaces = false;
        public boolean hideChatWhenSleeping = true;
        public boolean hideHudMessagesWhenSleeping = true;
        public float textScale = 1.0f;
        public float imageScale = 1.0f;
    }

    public static class SummarySettings {
        public boolean enabled = true;
    }

    public static class WellRestedSettings {
        public boolean enabled = true;
        public Map<String, WellRestedLevel> levels = new HashMap<>();

        public WellRestedSettings() {
            levels.put("level1", defaultLevel(3, 0.01f, 0.08f, 0.04f, 0.02f, 0.25f, 0.25f, 0.25f, 0.07f, 0.04f, 0.02f, 0.02f, 0.01f, 0.01f, 2.0f));
            levels.put("level2", defaultLevel(5, 0.02f, 0.12f, 0.06f, 0.03f, 0.50f, 0.25f, 0.25f, 0.11f, 0.06f, 0.03f, 0.04f, 0.02f, 0.01f, 4.0f));
            levels.put("level3", defaultLevel(7, 0.03f, 0.16f, 0.09f, 0.04f, 0.75f, 0.50f, 0.25f, 0.15f, 0.08f, 0.04f, 0.05f, 0.03f, 0.01f, 6.0f));
            levels.put("level4", defaultLevel(10, 0.04f, 0.20f, 0.12f, 0.06f, 1.00f, 0.75f, 0.50f, 0.20f, 0.11f, 0.06f, 0.06f, 0.03f, 0.02f, 8.0f));
            levels.put("level5", defaultLevel(15, 0.05f, 0.25f, 0.15f, 0.08f, 1.50f, 1.00f, 0.50f, 0.25f, 0.14f, 0.07f, 0.07f, 0.04f, 0.02f, 10.0f));
        }

        private static WellRestedLevel defaultLevel(int durationMinutes, float regenBonus,
                float speed1, float speed2, float speed3,
                float strength1, float strength2, float strength3,
                float haste1, float haste2, float haste3,
                float attackSpeed1, float attackSpeed2, float attackSpeed3,
                float health) {
            WellRestedLevel level = new WellRestedLevel(durationMinutes, regenBonus);
            level.attributes.add(attributeBonus(ATTRIBUTE_MOVEMENT_SPEED, OPERATION_MULTIPLIED_BASE, speed1, speed2, speed3));
            level.attributes.add(attributeBonus(ATTRIBUTE_ATTACK_DAMAGE, OPERATION_ADD_VALUE, strength1, strength2, strength3));
            level.attributes.add(attributeBonus(ATTRIBUTE_BLOCK_BREAK_SPEED, OPERATION_MULTIPLIED_BASE, haste1, haste2, haste3));
            level.attributes.add(attributeBonus(ATTRIBUTE_ATTACK_SPEED, OPERATION_MULTIPLIED_BASE, attackSpeed1, attackSpeed2, attackSpeed3));
            level.attributes.add(attributeBonus(ATTRIBUTE_MAX_HEALTH, OPERATION_ADD_VALUE, health, health, health));
            return level;
        }

        public WellRestedLevel getLevel(int level) {
            return levels.getOrDefault("level" + level, levels.get("level1"));
        }
    }

    public static float attributeBonusScale(String operation) {
        return OPERATION_ADD_VALUE.equals(operation) ? 1f : 100f;
    }

    public static float attributeBonusLimit(String operation) {
        return ATTRIBUTE_BONUS_MAX / attributeBonusScale(operation);
    }

    public static AttributeBonus attributeBonus(String id, String operation, float phase1, float phase2, float phase3) {
        AttributeBonus bonus = new AttributeBonus();
        bonus.id = id;
        bonus.operation = operation;
        bonus.phase1 = phase1;
        bonus.phase2 = phase2;
        bonus.phase3 = phase3;
        return bonus;
    }

    public static class WellRestedLevel {
        public int durationMinutes;
        public float regenBonus;
        public List<AttributeBonus> attributes;
        public List<EffectBonus> effects;

        public WellRestedLevel(int durationMinutes, float regenBonus) {
            this.durationMinutes = durationMinutes;
            this.regenBonus = regenBonus;
            this.attributes = new ArrayList<>();
            this.effects = new ArrayList<>();
        }
    }

    public static class AttributeBonus {
        public String id = "";
        public String operation = "add_value";
        public float phase1 = 0.0f;
        public float phase2 = 0.0f;
        public float phase3 = 0.0f;
    }

    public static class EffectBonus {
        public String id = "";
        public int phase1 = -1;
        public int phase2 = -1;
        public int phase3 = -1;
    }

    public static class ScoringSettings {
        public int pointsPerDistance100 = 2;
        public int pointsPerBlock = 3;
        public int pointsPerMob = 15;
        public int pointsPerJump10 = 1;
        public int penaltyPerDeath = 30;
    }

    public static class MvpSettings {
        public boolean enabled = true;
        public int minScoreRequired = 10;
        public int wellRestedDurationMinutes = 21;
    }

    public static class ExperienceSettings {
        public boolean enabled = true;
        public float experiencePerPoint = 0.03f;
        public int maxExperiencePerSleep = 0;
    }

    public static class ComfortSettings {
        public boolean enabled = true;
        public int scanRadius = 5;
        public ComfortWeights weights = new ComfortWeights();
        public int nightmareThreshold = -1;
        public int sleepBlockThreshold = -2;
        public boolean nightmareEnabled = true;
        public boolean sleepBlockEnabled = true;
    }

    public static class ComfortWeights {
        public int lighting = 1;
        public int carpet = 1;
        public int furniture = 1;
        public int decoration = 1;
        public int structure = 1;
        public int macabre = -1;
        public int hostile = -1;
        public int dark = -1;
    }

    public static class ServerSettings {
        public boolean resetPhantomTimerForNonSleepers = true;
        public boolean suppressVanillaSleepMessages = true;
    }

    public static class IntegrationSettings {
        public boolean sereneSeasons = true;
        public boolean eclipticSeasons = true;
    }

    public static class UISettings {
        public String theme = "classic";
        public String wellRestedHudPosition = HUD_POSITION_LEFT;
        public String wellRestedHudStyle = HUD_STYLE_MOONLIGHT;
        public boolean hideWellRestedHud = false;
        public boolean hideSleepingPlayersHud = false;
        public String sleepingPlayersHudPosition = HUD_POSITION_LEFT;
        public int summaryScale = 1;
        public boolean showComfortTooltip = true;

        public void copyPersonal(UISettings other) {
            summaryScale = other.summaryScale;
            showComfortTooltip = other.showComfortTooltip;
        }

        public boolean samePersonal(UISettings other) {
            return summaryScale == other.summaryScale && showComfortTooltip == other.showComfortTooltip;
        }
    }
}
