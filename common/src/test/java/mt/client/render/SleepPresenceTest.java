package mt.client.render;

import mt.client.manager.SleepStateManager.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SleepPresenceTest {

    private static final int FADE_IN = 1000;
    private static final int FADE_OUT = 500;
    private static final long START = 10_000;

    private static SleepPresence asleep() {
        SleepPresence presence = new SleepPresence();
        presence.fade(START, Phase.FELL_ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(SleepPresence.Change.STARTED, presence.track(START, Phase.FELL_ASLEEP));
        return presence;
    }

    @Test
    void lyingDownStartsTheOverlayAndFadesItIn() {
        SleepPresence presence = asleep();
        assertTrue(presence.visible());
        assertFalse(presence.showing(), "nothing drawn before the first fade step");
        presence.fade(START, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(0f, presence.presence(), "no time passed, no fade");

        presence.fade(START + FADE_IN / 2, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(0.5f, presence.presence(), 1e-4f);
        assertTrue(presence.showing());

        presence.fade(START + FADE_IN * 3L, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(1f, presence.presence(), "presence never overshoots");
    }

    @Test
    void wakingFadesOutBeforeEnding() {
        SleepPresence presence = asleep();
        presence.fade(START + FADE_IN, Phase.ASLEEP, FADE_IN, FADE_OUT);
        long woke = START + 5_000;
        presence.fade(woke, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(SleepPresence.Change.NONE, presence.track(woke, Phase.WOKE_UP));

        presence.fade(woke + FADE_OUT / 2, Phase.AWAKE, FADE_IN, FADE_OUT);
        assertEquals(SleepPresence.Change.NONE, presence.track(woke + FADE_OUT / 2, Phase.AWAKE),
                "still fading out");
        assertTrue(presence.showing());

        long faded = woke + FADE_OUT;
        presence.fade(faded, Phase.AWAKE, FADE_IN, FADE_OUT);
        assertEquals(SleepPresence.Change.ENDED, presence.track(faded, Phase.AWAKE));
        assertFalse(presence.visible());
    }

    @Test
    void lyingBackDownQuicklyKeepsTheSameOverlay() {
        SleepPresence presence = asleep();
        long woke = START + 3_000;
        presence.track(woke, Phase.WOKE_UP);

        long back = woke + SleepPresence.DEBOUNCE_MS - 1;
        assertEquals(SleepPresence.Change.NONE, presence.track(back, Phase.FELL_ASLEEP),
                "the same overlay continues");
        assertTrue(presence.visible());
    }

    @Test
    void sleepingAgainAfterTheOverlayEndedStartsANewOne() {
        SleepPresence presence = asleep();
        presence.fade(START + FADE_IN, Phase.ASLEEP, FADE_IN, FADE_OUT);
        long woke = START + 4_000;
        presence.track(woke, Phase.WOKE_UP);
        presence.fade(woke + FADE_OUT, Phase.AWAKE, FADE_IN, FADE_OUT);
        assertEquals(SleepPresence.Change.ENDED, presence.track(woke + FADE_OUT, Phase.AWAKE));

        long again = woke + FADE_OUT + 1_000;
        assertEquals(SleepPresence.Change.STARTED, presence.track(again, Phase.FELL_ASLEEP));
    }

    @Test
    void lyingDownRightAfterWakingIsIgnoredUntilSettled() {
        SleepPresence presence = new SleepPresence();
        presence.track(START, Phase.WOKE_UP);
        assertEquals(SleepPresence.Change.NONE, presence.track(START + 50, Phase.FELL_ASLEEP));
        assertEquals(SleepPresence.Change.NONE, presence.track(START + SleepPresence.DEBOUNCE_MS - 1, Phase.ASLEEP));
        assertFalse(presence.visible());
        assertEquals(SleepPresence.Change.STARTED, presence.track(START + SleepPresence.DEBOUNCE_MS, Phase.ASLEEP));
    }

    @Test
    void fadeCountsFromTheMomentTheOverlayStarted() {
        SleepPresence presence = new SleepPresence();
        assertEquals(SleepPresence.Change.STARTED, presence.track(START, Phase.FELL_ASLEEP));
        presence.fade(START + FADE_IN / 2, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(0.5f, presence.presence(), 1e-4f);
    }

    @Test
    void lyingDownExactlyWhenSettledStartsANewOverlay() {
        SleepPresence presence = new SleepPresence();
        presence.track(START, Phase.WOKE_UP);
        assertEquals(SleepPresence.Change.STARTED,
                presence.track(START + SleepPresence.DEBOUNCE_MS, Phase.FELL_ASLEEP));
    }

    @Test
    void zeroFadeTimesSwitchWithinAMillisecond() {
        SleepPresence presence = asleep();
        presence.fade(START + 1, Phase.ASLEEP, 0, 0);
        assertEquals(1f, presence.presence());
        presence.fade(START + 2, Phase.AWAKE, 0, 0);
        assertEquals(0f, presence.presence());
    }

    @Test
    void neverOutsideTheUnitRange() {
        SleepPresence presence = asleep();
        boolean sleeping = true;
        for (long time = START; time < START + 60_000; time += 37) {
            if (time % 4_000 < 37) sleeping = !sleeping;
            presence.fade(time, sleeping ? Phase.ASLEEP : Phase.AWAKE, FADE_IN, FADE_OUT);
            assertTrue(presence.presence() >= 0f && presence.presence() <= 1f, "presence at " + time);
        }
    }

    @Test
    void switchingTheOverlayOffHidesItAtOnce() {
        SleepPresence presence = asleep();
        presence.fade(START + FADE_IN, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertTrue(presence.showing());

        presence.reset();

        assertFalse(presence.visible());
        assertFalse(presence.showing());
        assertEquals(0f, presence.presence());
    }

    @Test
    void switchingTheOverlayBackOnDuringSleepFadesItInAgain() {
        SleepPresence presence = asleep();
        presence.fade(START + FADE_IN, Phase.ASLEEP, FADE_IN, FADE_OUT);
        presence.reset();

        long back = START + 5_000;
        assertEquals(SleepPresence.Change.STARTED, presence.track(back, Phase.ASLEEP));
        presence.fade(back + FADE_IN / 2, Phase.ASLEEP, FADE_IN, FADE_OUT);
        assertEquals(0.5f, presence.presence(), 1e-4f, "it fades in from the moment it was switched on");
        assertEquals(SleepPresence.Change.NONE, presence.track(back + FADE_IN / 2, Phase.ASLEEP), "and starts only once");
    }

    @Test
    void nothingStartsWhileThePlayerIsAwake() {
        SleepPresence presence = new SleepPresence();
        assertEquals(SleepPresence.Change.NONE, presence.track(START, Phase.AWAKE));
        assertFalse(presence.visible());
    }
}
