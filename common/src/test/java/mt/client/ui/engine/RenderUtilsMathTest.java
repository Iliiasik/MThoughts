package mt.client.ui.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderUtilsMathTest {

    @Test
    void alphaByteCoversTheWholeRangeAndClamps() {
        assertEquals(0, RenderUtils.alphaByte(0f));
        assertEquals(128, RenderUtils.alphaByte(0.5f));
        assertEquals(255, RenderUtils.alphaByte(1f));
        assertEquals(0, RenderUtils.alphaByte(-2f));
        assertEquals(255, RenderUtils.alphaByte(7f));
        assertEquals(0, RenderUtils.alphaByte(Float.NaN));
    }

    @Test
    void easingsStartAndEndExactlyAndNeverGoBack() {
        assertEquals(0f, RenderUtils.easeInOut(0f));
        assertEquals(1f, RenderUtils.easeInOut(1f));
        assertEquals(0.5f, RenderUtils.easeInOut(0.5f), 1e-6f);
        assertEquals(0.125f, RenderUtils.easeInOut(0.25f), 1e-6f);
        assertEquals(0.875f, RenderUtils.easeInOut(0.75f), 1e-6f);
        assertEquals(0.5f, RenderUtils.smoothstep(0.5f), 1e-6f);
        assertEquals(0.15625f, RenderUtils.smoothstep(0.25f), 1e-6f);
        assertEquals(0f, RenderUtils.smoothstep(-1f));
        assertEquals(1f, RenderUtils.smoothstep(2f));
        float easeBefore = 0f;
        float smoothBefore = 0f;
        for (int step = 1; step <= 100; step++) {
            float t = step / 100f;
            assertTrue(RenderUtils.easeInOut(t) >= easeBefore, "ease went back at " + t);
            assertTrue(RenderUtils.smoothstep(t) >= smoothBefore, "smoothstep went back at " + t);
            easeBefore = RenderUtils.easeInOut(t);
            smoothBefore = RenderUtils.smoothstep(t);
        }
    }

    @Test
    void mixBlendsEachChannelOnItsOwn() {
        assertEquals(0x102030, RenderUtils.mix(0x102030, 0xF0E0D0, 0f));
        assertEquals(0xF0E0D0, RenderUtils.mix(0x102030, 0xF0E0D0, 1f));
        assertEquals(0x808080, RenderUtils.mix(0x000000, 0xFFFFFF, 0.5f) & 0xFEFEFE | 0x808080 & 0x010101);
        assertEquals(0xFF0000, RenderUtils.mix(0xFF0000, 0xFF0000, 0.3f));
    }

    @Test
    void contentIsCenteredInItsBox() {
        assertEquals(15, RenderUtils.centeredX(10, 30, 20));
        assertEquals(10, RenderUtils.centeredX(10, 30, 30));
        assertEquals(5, RenderUtils.centeredX(10, 30, 40), "wider content hangs out on both sides");
    }

    @Test
    void textIsCenteredWithoutTheGapAfterItsLastLetter() {
        assertEquals(6, RenderUtils.centeredX(0, 81, 70), "6 pixels on both sides of 69 visible ones");
        assertEquals(5, RenderUtils.centeredX(0, 80, 70), "5 pixels on the left and 6 on the right");
    }

    @Test
    void shadowedTextSitsOnePixelHigher() {
        assertEquals(10 + 6, RenderUtils.centeredTextY(10, 20, 1f, false));
        assertEquals(10 + 6, RenderUtils.centeredTextY(10, 21, 1f, true));
        assertEquals(10 + 2, RenderUtils.centeredTextY(10, 20, 2f, false));
    }
}
