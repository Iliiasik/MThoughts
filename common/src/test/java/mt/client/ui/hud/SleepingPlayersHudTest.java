package mt.client.ui.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SleepingPlayersHudTest {

    private static final float FADE_DURATION_MS = 160.0f;

    private static int framesUntilOpaque(float frameMs) {
        float alpha = 0f;
        long now = 1_000_000L;
        long previous = 0L;
        int frames = 0;
        while (alpha < 1.0f && frames < 10_000) {
            alpha = Math.min(1.0f, alpha + SleepingPlayersHud.fadeStep(now, previous));
            previous = now;
            now += (long) frameMs;
            frames++;
        }
        return frames;
    }

    @Test
    void theFadeTakesTheSameTimeAtAnyFrameRate() {
        float at30 = framesUntilOpaque(1000f / 30f) * (1000f / 30f);
        float at60 = framesUntilOpaque(1000f / 60f) * (1000f / 60f);
        float at144 = framesUntilOpaque(1000f / 144f) * (1000f / 144f);

        assertEquals(FADE_DURATION_MS, at30, 50f, "fade duration drifted at 30 fps");
        assertEquals(FADE_DURATION_MS, at60, 50f, "fade duration drifted at 60 fps");
        assertEquals(FADE_DURATION_MS, at144, 50f, "fade duration drifted at 144 fps");
    }

    @Test
    void aHigherFrameRateNeedsMoreFramesForTheSameFade() {
        int at30 = framesUntilOpaque(1000f / 30f);
        int at144 = framesUntilOpaque(1000f / 144f);

        assertTrue(at144 > at30,
                "the fade is still counted in frames rather than in time");
    }

    @Test
    void theFirstFrameNeverJumps() {
        float step = SleepingPlayersHud.fadeStep(1_000_000L, 0L);

        assertTrue(step > 0f && step <= 0.2f, "unexpected first step: " + step);
    }

    @Test
    void aLagSpikeDoesNotSnapTheHudOpen() {
        float step = SleepingPlayersHud.fadeStep(1_005_000L, 1_000_000L);

        assertTrue(step <= 100.0f / FADE_DURATION_MS + 1e-6f,
                "a five second stall produced a step of " + step);
    }

    @Test
    void aClockGoingBackwardsNeverProducesANegativeStep() {
        assertTrue(SleepingPlayersHud.fadeStep(1_000_000L, 1_005_000L) >= 0f);
    }

    @Test
    void theFadeIsMonotonicAndReachesFullOpacity() {
        float previous = -1f;
        float alpha = 0f;
        long now = 1_000_000L;
        long last = 0L;
        for (int i = 0; i < 60; i++) {
            alpha = Math.min(1.0f, alpha + SleepingPlayersHud.fadeStep(now, last));
            assertTrue(alpha >= previous, "the fade went backwards at frame " + i);
            assertTrue(alpha <= 1.0f, "the fade overshot at frame " + i);
            previous = alpha;
            last = now;
            now += 16L;
        }
        assertEquals(1.0f, alpha, 1e-6f, "the hud never became fully visible");
    }

    @Test
    void halfTheDurationGivesRoughlyHalfTheOpacity() {
        float alpha = 0f;
        long now = 1_000_000L;
        long previous = 0L;
        for (int i = 0; i < 5; i++) {
            alpha = Math.min(1.0f, alpha + SleepingPlayersHud.fadeStep(now, previous));
            previous = now;
            now += 16L;
        }

        assertTrue(alpha > 0.3f && alpha < 0.7f, "unexpected midpoint opacity: " + alpha);
    }

    @Test
    void theHudShowsOnlyWhileSomeoneSleeps() {
        try {
            SleepingPlayersHud.updateSleepingCount(2, 5);
            assertTrue(SleepingPlayersHud.wantsToShow());
            SleepingPlayersHud.updateSleepingCount(0, 5);
            assertFalse(SleepingPlayersHud.wantsToShow(), "nobody sleeps");
            SleepingPlayersHud.updateSleepingCount(1, 0);
            assertFalse(SleepingPlayersHud.wantsToShow(), "no players counted yet");
            SleepingPlayersHud.updateSleepingCount(1, 1);
            assertTrue(SleepingPlayersHud.wantsToShow(), "a lone player in bed");
            SleepingPlayersHud.reset();
            assertFalse(SleepingPlayersHud.wantsToShow(), "leaving the world clears the counts");
        } finally {
            SleepingPlayersHud.reset();
        }
    }

    @Test
    void fadingStopsAtFullAndAtNothing() {
        assertEquals(0.6f, SleepingPlayersHud.advance(0.5f, true, 0.1f), 1e-6f);
        assertEquals(1.0f, SleepingPlayersHud.advance(0.95f, true, 0.1f));
        assertEquals(0.4f, SleepingPlayersHud.advance(0.5f, false, 0.1f), 1e-6f);
        assertEquals(0.0f, SleepingPlayersHud.advance(0.05f, false, 0.1f));
    }

    @Test
    void theHudSitsInTheChosenUpperCorner() {
        assertEquals(10, SleepingPlayersHud.left(false, 400, 60, 10));
        assertEquals(330, SleepingPlayersHud.left(true, 400, 60, 10));
    }

    @Test
    void onTheRightTheHudStaysBelowTheEffectIcons() {
        assertEquals(10, SleepingPlayersHud.top(true, false, false, 10));
        assertEquals(29, SleepingPlayersHud.top(true, true, false, 10));
        assertEquals(55, SleepingPlayersHud.top(true, false, true, 10));
        assertEquals(55, SleepingPlayersHud.top(true, true, true, 10));
        assertEquals(80, SleepingPlayersHud.top(true, true, false, 80));
        assertEquals(10, SleepingPlayersHud.top(false, true, true, 10), "there are no icons on the left");
    }
}
