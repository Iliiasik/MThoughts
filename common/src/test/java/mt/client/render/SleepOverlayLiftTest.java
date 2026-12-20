package mt.client.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SleepOverlayLiftTest {

    @Test
    void keepsLayoutWhenTextEndsAboveButton() {
        assertEquals(0, SleepOverlayRenderer.liftAboveLeaveBed(600, 180, 519));
    }

    @Test
    void keepsLayoutWhenTextTouchesMargin() {
        assertEquals(0, SleepOverlayRenderer.liftAboveLeaveBed(240, 72, 196));
    }

    @Test
    void liftsByOverlapWhenTextReachesButton() {
        assertEquals(1, SleepOverlayRenderer.liftAboveLeaveBed(240, 72, 197));
        assertEquals(14, SleepOverlayRenderer.liftAboveLeaveBed(240, 72, 210));
    }

    @Test
    void neverLiftsAboveScreenTop() {
        assertEquals(30, SleepOverlayRenderer.liftAboveLeaveBed(240, 30, 260));
        assertEquals(0, SleepOverlayRenderer.liftAboveLeaveBed(240, -5, 260));
    }
}
