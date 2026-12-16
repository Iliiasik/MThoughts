package mt.client.ui.hud;

import mt.MTConstants;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class WellRestedHudTest {

    private static ResourceLocation texture(String style, String name) {
        return MTConstants.id("textures/gui/shared/hud/" + style + "/" + name + ".png");
    }

    @Test
    void eachStyleDrawsFromItsOwnFolder() {
        for (String style : MidnightThoughtsConfig.HUD_STYLES) {
            WellRestedHud.Textures textures = WellRestedHud.textures(style);
            assertEquals(texture(style, "well_rested"), textures.icon());
            assertEquals(texture(style, "mvp"), textures.mvp());
            assertEquals(texture(style, "scale"), textures.scale());
            assertEquals(texture(style, "fill"), textures.fill());
        }
    }

    @Test
    void eachLevelHasItsOwnTexture() {
        String[] names = {"first", "second", "third", "fourth", "fifth"};
        for (String style : MidnightThoughtsConfig.HUD_STYLES) {
            for (int level = 1; level <= names.length; level++) {
                assertEquals(texture(style, "wr_" + names[level - 1] + "_level"),
                        WellRestedHud.textures(style).level(level, false), style + " level " + level);
            }
        }
    }

    @Test
    void mvpAndOutOfRangeLevelsShowNoLevelTexture() {
        WellRestedHud.Textures textures = WellRestedHud.textures(MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT);
        assertNull(textures.level(3, true));
        assertNull(textures.level(0, false));
        assertNull(textures.level(6, false));
        assertNull(textures.level(-1, false));
    }

    @Test
    void unknownStyleFallsBackToMoonlight() {
        WellRestedHud.Textures moonlight = WellRestedHud.textures(MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT);
        assertEquals(moonlight, WellRestedHud.textures("../evil"));
        assertEquals(moonlight, WellRestedHud.textures(""));
        assertEquals(moonlight, WellRestedHud.textures(null));
        assertNotEquals(moonlight, WellRestedHud.textures(MidnightThoughtsConfig.HUD_STYLE_AMBER));
    }

    @Test
    void barEmptiesWithTheRemainingTime() {
        int full = WellRestedHud.TEX_FILL_W;
        assertEquals(full, WellRestedHud.fillWidth(1200, 1200));
        assertEquals(full / 2, WellRestedHud.fillWidth(600, 1200));
        assertEquals(0, WellRestedHud.fillWidth(0, 1200));
    }

    @Test
    void barStaysInsideItsFrameOnOddData() {
        int full = WellRestedHud.TEX_FILL_W;
        assertEquals(full, WellRestedHud.fillWidth(5000, 1200), "more time left than the duration");
        assertEquals(0, WellRestedHud.fillWidth(-5, 1200));
        assertEquals(0, WellRestedHud.fillWidth(100, 0), "no duration yet");
        assertEquals(1, WellRestedHud.fillWidth(1, 50), "the last tick still shows");
        assertEquals(full, WellRestedHud.fillWidth(1, 1), "a one tick effect is full at the start");
    }
}
