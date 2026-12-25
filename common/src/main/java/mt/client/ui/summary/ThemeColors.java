package mt.client.ui.summary;

import mt.cache.ServerConfigCache;
import mt.client.ui.engine.RenderUtils;
import mt.config.MidnightThoughtsConfig;
import mt.config.MidnightThoughtsConfigValidation;
import mt.network.packet.SyncConfigPacket;

public class ThemeColors {

    private static final ThemeColor VANILLA = uniform(TextStyle.shadowed(0xFFFFFF));
    private static final ThemeColor CLASSIC = uniform(TextStyle.flat(0x4F391F));
    private static final ThemeColor TECH = uniform(TextStyle.shadowed(0xFFFFFF));
    private static final ThemeColor MAGIC = uniform(TextStyle.flat(0x2C0D26));
    private static final ThemeColor FALLBACK = new ThemeColor(
            TextStyle.flat(0x1a1a1a),
            TextStyle.flat(0x1a1a1a),
            TextStyle.flat(0x1a1a1a),
            TextStyle.flat(0x5a3a1a),
            TextStyle.flat(0x1a1a1a)
    );

    private static ThemeColor uniform(TextStyle style) {
        return new ThemeColor(style, style, style, style, style);
    }

    public static String currentTheme() {
        SyncConfigPacket cached = ServerConfigCache.get();
        if (cached != null && MidnightThoughtsConfigValidation.isValidTheme(cached.theme())) {
            return cached.theme();
        }
        return MidnightThoughtsConfig.getInstance().getUi().theme;
    }

    public static ThemeColor current() {
        return getThemeColors(currentTheme());
    }

    public static ThemeColor getThemeColors(String theme) {
        return switch (theme) {
            case "vanilla" -> VANILLA;
            case "classic" -> CLASSIC;
            case "tech" -> TECH;
            case "magic" -> MAGIC;
            default -> FALLBACK;
        };
    }

    public record TextStyle(int color, boolean shadow) {

        public static TextStyle shadowed(int color) {
            return new TextStyle(color, true);
        }

        public static TextStyle flat(int color) {
            return new TextStyle(color, false);
        }

        public int unusedEdge() {
            return shadow ? 0 : 1;
        }

        public int argb(float alpha) {
            return (Math.max(RenderUtils.MIN_FONT_ALPHA, (int) (alpha * 255)) << 24) | color;
        }
    }

    public record ThemeColor(
            TextStyle badge,
            TextStyle days,
            TextStyle tooltip,
            TextStyle sleepingHud,
            TextStyle table
    ) {}
}
