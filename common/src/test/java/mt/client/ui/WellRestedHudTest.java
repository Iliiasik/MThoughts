package mt.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WellRestedHudTest {

    @Test
    void eachLevelHasItsOwnTexture() {
        for (int level = 1; level <= 5; level++) {
            assertNotNull(WellRestedHud.levelTexture(level, false));
        }
        assertTrue(WellRestedHud.levelTexture(1, false).getPath().endsWith("wr_first_level.png"));
        assertTrue(WellRestedHud.levelTexture(5, false).getPath().endsWith("wr_fifth_level.png"));
        assertNotEquals(WellRestedHud.levelTexture(1, false), WellRestedHud.levelTexture(5, false));
    }

    @Test
    @SuppressWarnings("ConstantValue")
    void mvpAndOutOfRangeLevelsShowNoLevelTexture() {
        assertNull(WellRestedHud.levelTexture(3, true));
        assertNull(WellRestedHud.levelTexture(0, false));
        assertNull(WellRestedHud.levelTexture(6, false));
        assertNull(WellRestedHud.levelTexture(-1, false));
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
