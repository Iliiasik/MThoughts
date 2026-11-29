package mt.common;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeightedPickTest {

    @Test
    void anEmptyListGivesNothing() {
        assertNull(WeightedPick.pick(List.of(), UserSlide::rarity));
    }

    @Test
    void aSlideWithoutWeightIsNeverPickedNextToWeightedOnes() {
        List<UserSlide> slides = List.of(new UserSlide("never", 0.0f), new UserSlide("always", 1.0f));
        for (int i = 0; i < 500; i++) {
            assertEquals("always", Objects.requireNonNull(WeightedPick.pick(slides, UserSlide::rarity)).text());
        }
    }

    @Test
    void heavierSlidesComeUpMoreOften() {
        List<UserSlide> slides = List.of(new UserSlide("rare", 0.1f), new UserSlide("common", 0.9f));
        int common = 0;
        for (int i = 0; i < 5000; i++) {
            if (Objects.requireNonNull(WeightedPick.pick(slides, UserSlide::rarity)).text().equals("common")) common++;
        }
        assertTrue(common > 4000 && common < 4900, "common slide came up " + common + " times out of 5000");
    }

    @Test
    void rarityOutsideTheRangeFallsBackOrClamps() {
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(-1.0f));
        assertEquals(UserSlide.DEFAULT_RARITY, UserSlide.clampRarity(Float.NaN));
        assertEquals(UserSlide.MAX_RARITY, UserSlide.clampRarity(1.0e9f));
    }
}
