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

    @Test
    void withoutAnyWeightEveryItemStillComesUp() {
        List<String> items = List.of("a", "b", "c");
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int draw = 0; draw < 300; draw++) seen.add(WeightedPick.pick(items, item -> item.equals("b") ? -1.0 : 0.0));
        assertEquals(java.util.Set.copyOf(items), seen, "zero and negative weights mean an even pick");
    }

    @Test
    void weightsWorkWhateverTheirTotal() {
        int heavy = 0;
        for (int i = 0; i < 4000; i++) {
            if ("heavy".equals(WeightedPick.pick(List.of("light", "heavy"), item -> item.equals("heavy") ? 3.0 : 1.0))) heavy++;
        }
        assertTrue(heavy > 2700 && heavy < 3300, "the item with three quarters of the weight came up " + heavy + " times out of 4000");
    }

    @Test
    void aSingleWeightedItemIsAlwaysPicked() {
        for (int draw = 0; draw < 100; draw++) {
            assertEquals("last", WeightedPick.pick(List.of("first", "middle", "last"), item -> item.equals("last") ? 0.5 : 0.0));
        }
    }
}
