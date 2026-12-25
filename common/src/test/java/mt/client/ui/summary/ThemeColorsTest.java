package mt.client.ui.summary;

import mt.cache.ServerConfigCache;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.SyncConfigPacket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemeColorsTest {

    private static String withThemes(String local, String server, java.util.function.Supplier<String> read) {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.getInstance();
        String before = config.getUi().theme;
        config.getUi().theme = local;
        try {
            if (server != null) {
                MidnightThoughtsConfig sent = MidnightThoughtsConfig.defaults();
                sent.getUi().theme = server;
                ServerConfigCache.apply(SyncConfigPacket.of(sent));
            }
            return read.get();
        } finally {
            ServerConfigCache.clear();
            config.getUi().theme = before;
        }
    }

    @Test
    void theServerThemeWinsWhileConnected() {
        assertEquals("tech", withThemes("magic", "tech", ThemeColors::currentTheme));
        assertEquals("magic", withThemes("magic", null, ThemeColors::currentTheme));
    }

    @Test
    void anUnknownServerThemeFallsBackToTheLocalOne() {
        assertEquals("vanilla", withThemes("vanilla", "neon", ThemeColors::currentTheme));
    }

    @Test
    void everyShippedThemeHasItsOwnColors() {
        ThemeColors.ThemeColor fallback = ThemeColors.getThemeColors("neon");
        for (String theme : MidnightThoughtsConfig.THEMES) {
            assertNotSame(fallback, ThemeColors.getThemeColors(theme), theme + " uses the fallback colors");
        }
    }

    @Test
    void texturesFollowTheThemeWhenItChanges() {
        assertEquals("midnightthoughts:textures/gui/tech/clock.png",
                withThemes("tech", null, () -> SummaryConstants.getClockTexture().toString()));
        assertEquals("midnightthoughts:textures/gui/magic/clock.png",
                withThemes("magic", null, () -> SummaryConstants.getClockTexture().toString()));
        assertEquals("midnightthoughts:textures/gui/vanilla/frame.png",
                withThemes("classic", "vanilla", () -> SummaryConstants.getFrameTexture().toString()));
    }

    @Test
    void theShadowFillsTheEdgeAfterTheText() {
        assertEquals(0, ThemeColors.TextStyle.shadowed(0x123456).unusedEdge());
        assertEquals(1, ThemeColors.TextStyle.flat(0x123456).unusedEdge());
    }

    @Test
    void textNeverBecomesFullyInvisible() {
        ThemeColors.TextStyle style = ThemeColors.TextStyle.flat(0x123456);
        assertEquals(0x123456, style.argb(0f) & 0xFFFFFF);
        assertTrue((style.argb(0f) >>> 24) > 0, "fully transparent text breaks font rendering");
        assertEquals(0xFF, style.argb(1f) >>> 24);
    }
}
