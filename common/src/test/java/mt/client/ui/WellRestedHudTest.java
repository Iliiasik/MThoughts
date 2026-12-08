package mt.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WellRestedHudTest {

    @Test
    void levelIsShownAsARomanNumeral() {
        assertEquals("I", WellRestedHud.roman(1, false));
        assertEquals("III", WellRestedHud.roman(3, false));
        assertEquals("V", WellRestedHud.roman(5, false));
    }

    @Test
    void mvpAndOutOfRangeLevelsShowNoNumeral() {
        assertEquals("", WellRestedHud.roman(3, true));
        assertEquals("", WellRestedHud.roman(0, false));
        assertEquals("", WellRestedHud.roman(6, false));
        assertEquals("", WellRestedHud.roman(-1, false));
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
