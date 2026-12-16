package mt.client.ui.summary;

import mt.MTConstants;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class SummaryConstants {

    public static final int FRAME_TEXTURE_WIDTH = 260;
    public static final int FRAME_TEXTURE_HEIGHT = 200;

    public static final int INFO_TEXTURE_WIDTH = 220;
    public static final int INFO_TEXTURE_HEIGHT = 160;

    public static final int BADGE_TEXTURE_WIDTH = 14;
    public static final int BADGE_TEXTURE_HEIGHT = 14;
    public static final int BADGE_BORDER = 2;
    public static final int BADGE_INSET = 3;

    public static final int UNDERLINE_TEXTURE_WIDTH = 32;
    public static final int UNDERLINE_TEXTURE_HEIGHT = 1;
    public static final int UNDERLINE_CAP = 8;
    public static final int UNDERLINE_OVERHANG = 4;

    public static final int TOOLTIP_TEXTURE_WIDTH = 16;
    public static final int TOOLTIP_TEXTURE_HEIGHT = 16;
    public static final int TOOLTIP_BORDER = 2;

    public static final int STATS_TABLE_TEXTURE_WIDTH = 138;
    public static final int STATS_TABLE_TEXTURE_HEIGHT = 98;

    public static final int BOOK_CLOCK_TEXTURE_WIDTH = 42;
    public static final int PLANCHET_CLOCK_TEXTURE_WIDTH = 64;
    public static final int CLOCK_TEXTURE_HEIGHT = 42;

    public static final int ACHIEVEMENT_TEXTURE_SIZE = 24;

    public static final int CHIP_TEXTURE_WIDTH = 64;
    public static final int CHIP_TEXTURE_HEIGHT = 14;
    public static final int CHIP_INSET = 4;

    public static final int BUTTON_TEXTURE_SIZE = 16;

    public static final int SLEEPING_HUD_TEXTURE_WIDTH = 26;
    public static final int SLEEPING_HUD_TEXTURE_HEIGHT = 16;

    private static final Map<String, Map<String, ResourceLocation>> THEMED = new HashMap<>();

    private static ResourceLocation themed(String name) {
        String theme = ThemeColors.currentTheme();
        return THEMED.computeIfAbsent(theme, key -> new HashMap<>())
                .computeIfAbsent(name, key -> MTConstants.id("textures/gui/" + theme + "/" + key + ".png"));
    }

    public static ResourceLocation getFrameTexture() {
        return themed("frame");
    }

    public static ResourceLocation getInfoTexture() {
        return themed("info");
    }

    public static ResourceLocation getBadgeTexture() {
        return themed("badge");
    }

    public static ResourceLocation getUnderlineTexture() {
        return themed("underline");
    }

    public static ResourceLocation getStatsTableTexture() {
        return themed("stats_table");
    }

    public static ResourceLocation getAchievementTexture() {
        return themed("achievement_badge");
    }

    public static ResourceLocation getClockTexture() {
        return themed("clock");
    }

    public static ResourceLocation getChipTexture() {
        return themed("days");
    }

    public static ResourceLocation getTooltipTexture() {
        return themed("tooltip");
    }

    public static ResourceLocation getComfortTexture(boolean achieved) {
        return themed(achieved ? "comfort_achieved" : "comfort_locked");
    }

    public static ResourceLocation getButtonTexture(boolean next) {
        return themed(next ? "button_right" : "button_left");
    }

    public static ResourceLocation getSleepingHudTexture() {
        return themed("sleeping_hud");
    }
}
