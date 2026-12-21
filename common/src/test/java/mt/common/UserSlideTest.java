package mt.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserSlideTest {

    @Test
    void weightsInsideTheRangeAreKept() {
        assertEquals(0.01f, UserSlide.clampRarity(0.01f));
        assertEquals(0.5f, UserSlide.clampRarity(0.5f));
        assertEquals(1.0f, UserSlide.clampRarity(1.0f));
    }

    @Test
    void weightsOutsideTheRangeAreClamped() {
        assertEquals(0.01f, UserSlide.clampRarity(0.001f));
        assertEquals(1.0f, UserSlide.clampRarity(7.0f));
    }

    @Test
    void zeroNegativeAndBrokenWeightsFallBackToTheDefault() {
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(0.0f));
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(-0.5f));
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(Float.NaN));
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(Float.POSITIVE_INFINITY));
    }
}
