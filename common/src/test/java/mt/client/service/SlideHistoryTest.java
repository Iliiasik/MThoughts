package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
            if (recent.size() > 15) recent.removeFirst();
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
    void identicalSlidesShareOneMemory() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = new ArrayList<>(pool(SlideCategory.LORE, 10));
        slides.add(Slide.of("LORE 0", SlideCategory.LORE));
        slides.add(Slide.of("LORE 0", SlideCategory.LORE));
        List<String> recent = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            String text = history.pick(SlideCategory.LORE, slides, List.of()).text();
            assertFalse(recent.contains(text), "a copy came back after " + recent.size() + " slides: " + text);
            recent.add(text);
            if (recent.size() > SlideHistory.memory(SlideCategory.LORE, 10)) recent.removeFirst();
        }
    }

    @Test
    void copiesNeverFillTheMemoryAndForceARepeat() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = List.of(Slide.of("loud", SlideCategory.FACT), Slide.of("loud", SlideCategory.FACT),
                Slide.of("loud", SlideCategory.FACT), Slide.of("loud", SlideCategory.FACT), Slide.of("quiet", SlideCategory.FACT));
        String previous = null;
        for (int i = 0; i < 500; i++) {
            String text = history.pick(SlideCategory.FACT, slides, List.of()).text();
            assertNotEquals(previous, text, "the same slide came twice in a row: " + text);
            previous = text;
        }
    }

    @Test
    void twoSlidesTakeTurns() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = List.of(Slide.of("one", SlideCategory.SURREAL), Slide.ofRare("two", SlideCategory.SURREAL, 0.01f));
        String previous = null;
        for (int i = 0; i < 200; i++) {
            String text = history.pick(SlideCategory.SURREAL, slides, List.of()).text();
            assertNotEquals(previous, text, "a slide came twice in a row: " + text);
            previous = text;
        }
    }

    @Test
    void nightmaresRememberAThirdOfThePool() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = pool(SlideCategory.NIGHTMARE, 28);
        int memory = SlideHistory.memory(SlideCategory.NIGHTMARE, 28);
        assertEquals(9, memory);
        List<String> recent = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            String text = history.pick(SlideCategory.NIGHTMARE, slides, List.of()).text();
            assertFalse(recent.contains(text), "a nightmare repeated after " + recent.size());
            recent.add(text);
            if (recent.size() > memory) recent.removeFirst();
        }
    }

    @Test
    void everySlideShowsUp() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = pool(SlideCategory.FACT, 60);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 2000; i++) seen.add(history.pick(SlideCategory.FACT, slides, List.of()).text());
        assertEquals(60, seen.size(), "slides never shown in 2000 draws");
    }

    @Test
    void heavierSlidesStillShowMoreOftenWithTheMemory() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = new ArrayList<>();
        for (int i = 0; i < 10; i++) slides.add(Slide.ofRare("heavy " + i, SlideCategory.LORE, 1.0f));
        for (int i = 0; i < 20; i++) slides.add(Slide.ofRare("light " + i, SlideCategory.LORE, 0.2f));
        int heavy = 0;
        int light = 0;
        for (int i = 0; i < 30000; i++) {
            if (history.pick(SlideCategory.LORE, slides, List.of()).text().startsWith("heavy")) heavy++;
            else light++;
        }
        assertTrue(heavy / 10.0 > light / 20.0 * 1.5, "a heavy slide showed " + heavy / 10.0 + " times, a light one " + light / 20.0);
    }

    @Test
    void theRarestSlideStillShowsUp() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = new ArrayList<>(pool(SlideCategory.SPECIAL, 9));
        slides.add(Slide.ofRare("rarest", SlideCategory.SPECIAL, 0.01f));
        int rarest = 0;
        for (int i = 0; i < 20000; i++) {
            if (history.pick(SlideCategory.SPECIAL, slides, List.of()).text().equals("rarest")) rarest++;
        }
        assertTrue(rarest > 0, "the rarest slide never showed up");
        assertTrue(rarest < 20000 / 10, "the rarest slide showed up " + rarest + " times");
    }

    @Test
    void aNewSlideAddedMidSessionShowsUpSoon() {
        SlideHistory history = new SlideHistory();
        List<Slide> slides = new ArrayList<>(pool(SlideCategory.LORE, 20));
        for (int i = 0; i < 50; i++) history.pick(SlideCategory.LORE, slides, List.of());
        slides.add(Slide.of("brand new", SlideCategory.LORE));
        boolean seen = false;
        for (int i = 0; i < 300 && !seen; i++) seen = history.pick(SlideCategory.LORE, slides, List.of()).text().equals("brand new");
        assertTrue(seen, "the new slide did not show up within 300 draws");
    }

    @Test
    void switchingCategoriesKeepsEachMemory() {
        SlideHistory history = new SlideHistory();
        List<Slide> lore = pool(SlideCategory.LORE, 20);
        List<Slide> facts = pool(SlideCategory.FACT, 20);
        List<String> recentLore = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            history.pick(SlideCategory.FACT, facts, List.of());
            String text = history.pick(SlideCategory.LORE, lore, List.of()).text();
            assertFalse(recentLore.contains(text), "lore repeated while facts were shown in between");
            recentLore.add(text);
            if (recentLore.size() > 10) recentLore.removeFirst();
        }
    }

    @Test
    void anEmptyPoolGivesNothing() {
        assertNull(new SlideHistory().pick(SlideCategory.LORE, List.of(), List.of()));
    }
}
