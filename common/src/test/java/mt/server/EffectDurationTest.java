package mt.server;

import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EffectDurationTest {
    private static final int TOTAL = 3600;
    private static final int PHASE = TOTAL / 3;

    private static MidnightThoughtsConfig.EffectBonus bonus(int first, int second, int third) {
        MidnightThoughtsConfig.EffectBonus bonus = new MidnightThoughtsConfig.EffectBonus();
        bonus.phase1 = first;
        bonus.phase2 = second;
        bonus.phase3 = third;
        return bonus;
    }

    @Test
    void anEffectOnlyInTheFirstPhaseLastsOnePhase() {
        assertEquals(PHASE, WellRestedBuffs.effectTicks(bonus(0, -1, -1), 0, TOTAL, TOTAL));
    }

    @Test
    void anEffectInTheFirstTwoPhasesLastsTwoPhases() {
        assertEquals(PHASE * 2, WellRestedBuffs.effectTicks(bonus(1, 1, -1), 0, TOTAL, TOTAL));
    }

    @Test
    void anEffectInEveryPhaseLastsUntilTheEnd() {
        assertEquals(TOTAL, WellRestedBuffs.effectTicks(bonus(0, 0, 0), 0, TOTAL, TOTAL));
    }

    @Test
    void aChangingLevelEndsWhereTheLevelChanges() {
        assertEquals(PHASE, WellRestedBuffs.effectTicks(bonus(0, 1, 1), 0, TOTAL, TOTAL));
        assertEquals(PHASE * 2, WellRestedBuffs.effectTicks(bonus(0, 1, 1), 1, TOTAL - PHASE, TOTAL));
    }

    @Test
    void theTimeLeftCountsFromWhereThePhaseStarted() {
        assertEquals(PHASE - 100, WellRestedBuffs.effectTicks(bonus(0, -1, -1), 0, TOTAL - 100, TOTAL));
    }

    @Test
    void aVeryShortEffectStillLastsATick() {
        assertEquals(2, WellRestedBuffs.effectTicks(bonus(0, -1, -1), 0, 2, 2));
    }
}
