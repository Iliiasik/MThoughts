package mt.server;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnapshotThrottleTest {
    private static final long GAP = 20;
    private static final UUID ALEX = UUID.randomUUID();
    private static final UUID STEVE = UUID.randomUUID();

    @Test
    void theFirstRequestIsAnsweredAtOnce() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);

        assertTrue(throttle.request(ALEX, 100));
        assertEquals(List.of(), throttle.due(100));
    }

    @Test
    void aRequestAfterTheGapIsAnsweredAtOnce() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);

        assertTrue(throttle.request(ALEX, 100 + GAP));
    }

    @Test
    void aRequestInsideTheGapWaitsAndIsAnsweredOnceWhenTheGapEnds() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);

        assertFalse(throttle.request(ALEX, 101));
        assertFalse(throttle.request(ALEX, 102));
        assertEquals(List.of(), throttle.due(100 + GAP - 1), "answered before the gap ended");
        assertEquals(List.of(ALEX), throttle.due(100 + GAP), "the waiting request was lost");
        assertEquals(List.of(), throttle.due(100 + GAP * 5), "a waiting request was answered twice");
    }

    @Test
    void theGapCountsFromTheLastAnswerEvenWhenItWasDelayed() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);
        throttle.request(ALEX, 101);
        throttle.due(100 + GAP);

        assertFalse(throttle.request(ALEX, 100 + GAP + 1));
        assertEquals(List.of(ALEX), throttle.due(100 + GAP * 2));
    }

    @Test
    void anAnswerOnRequestCancelsTheWaitingOne() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);
        throttle.request(ALEX, 101);

        assertTrue(throttle.request(ALEX, 100 + GAP));
        assertEquals(List.of(), throttle.due(100 + GAP * 3), "the player got the same snapshot twice");
    }

    @Test
    void playersDoNotSlowEachOtherDown() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);

        assertTrue(throttle.request(STEVE, 101));
        assertFalse(throttle.request(ALEX, 102));
        assertEquals(List.of(ALEX), throttle.due(100 + GAP));
    }

    @Test
    void aPlayerWhoLeftIsForgotten() {
        SnapshotThrottle throttle = new SnapshotThrottle(GAP);
        throttle.request(ALEX, 100);
        throttle.request(ALEX, 101);

        throttle.forget(ALEX);

        assertEquals(List.of(), throttle.due(100 + GAP), "a snapshot was due for a player who left");
        assertTrue(throttle.request(ALEX, 102), "a returning player had to wait");
    }
}
