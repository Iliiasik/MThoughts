package mt.client.ui.summary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsCountUpTest {

    private static final int[] VALUES = {120, 2431, 14, 1, 306, 0, 1_000_000, Integer.MAX_VALUE};

    @Test
    void startsAtZeroAndEndsAtTheRealValues() {
        assertArrayEquals(new int[VALUES.length], StatsPanelRenderer.counted(VALUES, 0));
        assertArrayEquals(new int[VALUES.length], StatsPanelRenderer.counted(VALUES, -500));
        assertArrayEquals(VALUES, StatsPanelRenderer.counted(VALUES, StatsPanelRenderer.COUNT_MAX_MS));
        assertArrayEquals(VALUES, StatsPanelRenderer.counted(VALUES, 60_000));
    }

    @Test
    void countsUpWithoutOvershootingOrGoingBack() {
        int[] previous = new int[VALUES.length];
        for (long time = 0; time <= StatsPanelRenderer.COUNT_MAX_MS + 100; time += 5) {
            int[] shown = StatsPanelRenderer.counted(VALUES, time);
            for (int i = 0; i < VALUES.length; i++) {
                assertTrue(shown[i] >= previous[i], "value " + i + " went back at " + time + " ms");
                assertTrue(shown[i] <= VALUES[i], "value " + i + " overshot at " + time + " ms");
            }
            previous = shown;
        }
    }

    @Test
    void biggerNumbersCountLongerButNeverTooLong() {
        long previous = 0;
        for (long value = 1; value <= Integer.MAX_VALUE; value *= 10) {
            long duration = StatsPanelRenderer.countDuration((int) value);
            assertTrue(duration >= previous, "duration shrank at " + value);
            assertTrue(duration <= StatsPanelRenderer.COUNT_MAX_MS, "duration too long at " + value);
            previous = duration;
        }
        assertEquals(StatsPanelRenderer.COUNT_BASE_MS, StatsPanelRenderer.countDuration(0));
        assertEquals(StatsPanelRenderer.COUNT_MAX_MS, StatsPanelRenderer.countDuration(Integer.MAX_VALUE));
        assertTrue(StatsPanelRenderer.countDuration(1_000_000) > StatsPanelRenderer.countDuration(100));
    }

    @Test
    void eachNumberStopsAtItsOwnTime() {
        int[] values = {100, 1_000_000};
        long small = StatsPanelRenderer.countDuration(100);
        int[] shown = StatsPanelRenderer.counted(values, small);
        assertEquals(100, shown[0], "the small number must be done");
        assertTrue(shown[1] < 1_000_000, "the big number must still be counting");
    }

    @Test
    void countingSlowsDownTowardTheEnd() {
        long half = StatsPanelRenderer.countDuration(1000) / 2;
        assertEquals(750, StatsPanelRenderer.counted(new int[]{1000}, half)[0], "three quarters at half time");
    }

    @Test
    void largeValuesDoNotOverflow() {
        int shown = StatsPanelRenderer.counted(new int[]{Integer.MAX_VALUE}, StatsPanelRenderer.COUNT_MAX_MS - 10)[0];
        assertTrue(shown > 0, "large value overflowed: " + shown);
    }
}
