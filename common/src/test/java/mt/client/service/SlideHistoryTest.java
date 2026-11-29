package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlideHistoryTest {

    private static List<Slide> pool(SlideCategory category, int size) {
        List<Slide> slides = new ArrayList<>();
        for (int i = 0; i < size; i++) slides.add(Slide.of(category.name() + " " + i, category));
        return slides;
    }

    @Test
    void memoryIsHalfThePoolAndAThirdForNightmares() {
        assertEquals(15, SlideHistory.memory(SlideCategory.LORE, 30));
        assertEquals(10, SlideHistory.memory(SlideCategory.SPECIAL, 20));
        assertEquals(2, SlideHistory.memory(SlideCategory.NIGHTMARE, 7));
        assertEquals(0, SlideHistory.memory(SlideCategory.FACT, 1));
    }

    @Test
    void noSlideRepeatsBeforeTheMemoryRunsOut() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = pool(SlideCategory.LORE, 30);
        List<String> recent = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            String text = history.pick(SlideCategory.LORE, slides, List.of()).text();
            assertFalse(recent.contains(text), "repeated after " + recent.size() + " slides");
            recent.add(text);
            if (recent.size() > 15) recent.remove(0);
        }
    }

    @Test
    void rareSlidesStayRare() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = new ArrayList<>(pool(SlideCategory.LORE, 29));
        slides.add(Slide.ofRare("rare", SlideCategory.LORE, 0.05f));
        Map<String, Integer> counts = new HashMap<>();
        int draws = 30000;
        for (int i = 0; i < draws; i++) counts.merge(history.pick(SlideCategory.LORE, slides, List.of()).text(), 1, Integer::sum);
        int rare = counts.getOrDefault("rare", 0);
        assertTrue(rare > 0, "the rare slide never showed up");
        assertTrue(rare < draws / 30 / 3, "the rare slide showed up " + rare + " times out of " + draws);
    }

    @Test
    void aSingleSlideKeepsShowing() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = pool(SlideCategory.SPECIAL, 1);
        for (int i = 0; i < 10; i++) assertEquals("SPECIAL 0", history.pick(SlideCategory.SPECIAL, slides, List.of()).text());
    }

    @Test
    void theFallbackFillsInWhenThePreferredPoolIsUsedUp() {
        SlideHistory history = new SlideHistory();
        List<Slide> custom = List.of(Slide.of("custom", SlideCategory.FACT));
        List<Slide> builtIn = pool(SlideCategory.FACT, 20);
        assertEquals("custom", history.pick(SlideCategory.FACT, custom, builtIn).text());
        for (int i = 0; i < 5; i++) {
            assertTrue(history.pick(SlideCategory.FACT, custom, builtIn).text().startsWith("FACT "),
                    "the custom slide repeated while built-in slides were fresh");
        }
    }

    @Test
    void categoriesHaveSeparateMemories() {
        SlideHistory history = new SlideHistory();
        List<Slide> lore = List.of(Slide.of("same", SlideCategory.LORE), Slide.of("other", SlideCategory.LORE),
                Slide.of("third", SlideCategory.LORE), Slide.of("fourth", SlideCategory.LORE));
        List<Slide> surreal = List.of(Slide.of("same", SlideCategory.SURREAL));
        String first = history.pick(SlideCategory.LORE, lore, List.of()).text();
        assertEquals("same", history.pick(SlideCategory.SURREAL, surreal, List.of()).text());
        assertTrue(lore.stream().anyMatch(slide -> slide.text().equals(first)));
    }

    @Test
    void anEmptyPoolGivesNothing() {
        assertNull(new SlideHistory().pick(SlideCategory.LORE, List.of(), List.of()));
    }
}
