package mt.client.ui.summary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClockTooltipTest {

    private static final long DAY = 24000L;

    @Test
    void showsTheMoonOfTheNightJustSlept() {
        assertEquals(0, ClockTooltip.sleptPhase(DAY), "first night is a full moon");
        assertEquals(1, ClockTooltip.sleptPhase(2 * DAY));
        assertEquals(4, ClockTooltip.sleptPhase(5 * DAY), "new moon");
        assertEquals(7, ClockTooltip.sleptPhase(8 * DAY));
        assertEquals(0, ClockTooltip.sleptPhase(9 * DAY), "the cycle repeats every eight nights");
    }

    @Test
    void theWholeMorningShowsTheSameNight() {
        for (long time = 0; time < DAY; time += 1000) {
            assertEquals(2, ClockTooltip.sleptPhase(3 * DAY + time), "at " + time);
        }
    }

    @Test
    void stayInRangeForAnyTime() {
        for (long time : new long[]{0, 1, DAY - 1, -DAY, Long.MAX_VALUE, 123_456_789_000L}) {
            int phase = ClockTooltip.sleptPhase(time);
            assertEquals(phase, Math.floorMod(phase, 8), "phase out of range at " + time);
        }
    }
}
