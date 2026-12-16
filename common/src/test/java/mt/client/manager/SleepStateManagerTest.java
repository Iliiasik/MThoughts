package mt.client.manager;

import mt.client.manager.SleepStateManager.Phase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SleepStateManagerTest {

    @Test
    void aNightGoesThroughEveryPhaseOnce() {
        SleepStateManager state = new SleepStateManager();
        assertEquals(Phase.AWAKE, state.phase());
        List<Phase> seen = new ArrayList<>();
        for (boolean sleeping : new boolean[]{false, true, true, true, false, false}) {
            state.tick(sleeping);
            seen.add(state.phase());
        }
        assertEquals(List.of(Phase.AWAKE, Phase.FELL_ASLEEP, Phase.ASLEEP, Phase.ASLEEP, Phase.WOKE_UP, Phase.AWAKE), seen);
    }

    @Test
    void onlyLyingInBedCountsAsSleeping() {
        assertTrue(Phase.FELL_ASLEEP.sleeping());
        assertTrue(Phase.ASLEEP.sleeping());
        assertFalse(Phase.WOKE_UP.sleeping());
        assertFalse(Phase.AWAKE.sleeping());
    }
}
