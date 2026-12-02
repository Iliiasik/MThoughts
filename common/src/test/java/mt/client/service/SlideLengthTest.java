package mt.client.service;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.repository.SlideRepository;
import mt.common.SupportedLanguages;
import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlideLengthTest {

    @Test
    void displayTimeGrowsFromTheMinimumToTheMaximum() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.defaults();
        config.getSleepOverlay().minSlideDisplayTimeMs = 6000;
        config.getSleepOverlay().maxSlideDisplayTimeMs = 8000;
        assertEquals(6000, config.getSlideDisplayTime(0.0f));
        assertEquals(7000, config.getSlideDisplayTime(0.5f));
        assertEquals(8000, config.getSlideDisplayTime(1.0f));
        assertEquals(6000, config.getSlideDisplayTime(-3.0f));
        assertEquals(8000, config.getSlideDisplayTime(7.0f));
    }

    @Test
    void equalBoundsAlwaysGiveTheMinimum() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.defaults();
        config.getSleepOverlay().minSlideDisplayTimeMs = 5000;
        config.getSleepOverlay().maxSlideDisplayTimeMs = 5000;
        assertEquals(5000, config.getSlideDisplayTime(1.0f));
    }

    @Test
    void longerSlidesGetALaterPositionInEveryLanguage() {
        SlideRepository repository = CustomSlideSelectionTest.builtInSlides();
        for (String language : SupportedLanguages.codes()) {
            SlideRepository.LengthRange range = repository.lengthRange(language);
            assertTrue(range.longest() > range.shortest(), "no length spread in " + language);
            List<Slide> slides = new ArrayList<>(repository.getSlidesByCategory(language, SlideCategory.FACT));
            slides.sort(Comparator.comparingInt(slide -> slide.text().length()));
            float shortest = range.position(slides.get(0).text().length());
            float longest = range.position(slides.get(slides.size() - 1).text().length());
            assertEquals(0.0f, shortest, "the shortest fact in " + language);
            assertEquals(1.0f, longest, "the longest fact in " + language);
        }
    }

    @Test
    void formattingCodesDoNotCountAsLength() {
        assertEquals(5, Slide.of("§bHello§r", SlideCategory.FACT).plainLength());
        assertEquals(Slide.of("Plain text", SlideCategory.LORE).plainLength(),
                Slide.of("§l§6Plain §otext", SlideCategory.LORE).plainLength());
    }

    @Test
    void theRangeIsTheTenthAndNinetiethPercentileOfEveryLanguage() {
        SlideRepository repository = CustomSlideSelectionTest.builtInSlides();
        for (String language : SupportedLanguages.codes()) {
            List<Integer> sizes = new ArrayList<>();
            for (SlideCategory category : SlideCategory.values()) {
                for (Slide slide : repository.getSlidesByCategory(language, category)) sizes.add(slide.plainLength());
            }
            sizes.sort(null);
            int last = sizes.size() - 1;
            SlideRepository.LengthRange range = repository.lengthRange(language);
            assertEquals(sizes.get(Math.round(last * 0.1f)), range.shortest(), "short edge in " + language);
            assertEquals(sizes.get(Math.round(last * 0.9f)), range.longest(), "long edge in " + language);
        }
    }

    @Test
    void positionsAreLinearBetweenTheEdgesAndClamped() {
        SlideRepository.LengthRange range = new SlideRepository.LengthRange(100, 200);
        assertEquals(0.0f, range.position(100));
        assertEquals(0.25f, range.position(125));
        assertEquals(0.5f, range.position(150));
        assertEquals(1.0f, range.position(200));
        assertEquals(0.0f, range.position(10));
        assertEquals(1.0f, range.position(900));
    }

    @Test
    void aLongerSlideNeverGetsLessTime() {
        SlideRepository repository = CustomSlideSelectionTest.builtInSlides();
        MidnightThoughtsConfig config = MidnightThoughtsConfig.defaults();
        config.getSleepOverlay().minSlideDisplayTimeMs = 3000;
        config.getSleepOverlay().maxSlideDisplayTimeMs = 15000;
        for (String language : SupportedLanguages.codes()) {
            SlideRepository.LengthRange range = repository.lengthRange(language);
            List<Slide> slides = new ArrayList<>();
            for (SlideCategory category : SlideCategory.values()) slides.addAll(repository.getSlidesByCategory(language, category));
            slides.sort(Comparator.comparingInt(Slide::plainLength));
            int previous = 0;
            for (Slide slide : slides) {
                int time = config.getSlideDisplayTime(range.position(slide.plainLength()));
                assertTrue(time >= previous, "a longer slide got less time in " + language + ": " + slide.text());
                assertTrue(time >= 3000 && time <= 15000, "time outside the bounds in " + language + ": " + time);
                previous = time;
            }
        }
    }

    @Test
    void aBareMinorityOfSlidesSitsOnEachEdge() {
        SlideRepository repository = CustomSlideSelectionTest.builtInSlides();
        for (String language : SupportedLanguages.codes()) {
            SlideRepository.LengthRange range = repository.lengthRange(language);
            int total = 0;
            int shortest = 0;
            int longest = 0;
            for (SlideCategory category : SlideCategory.values()) {
                for (Slide slide : repository.getSlidesByCategory(language, category)) {
                    float position = range.position(slide.plainLength());
                    total++;
                    if (position == 0.0f) shortest++;
                    if (position == 1.0f) longest++;
                }
            }
            assertTrue(shortest * 100 / total <= 15, shortest + " of " + total + " slides get the minimum in " + language);
            assertTrue(longest * 100 / total <= 15, longest + " of " + total + " slides get the maximum in " + language);
        }
    }

    @Test
    void anUnknownLanguageMeasuresTheEnglishSlides() {
        SlideRepository repository = CustomSlideSelectionTest.builtInSlides();
        assertEquals(repository.lengthRange(SupportedLanguages.DEFAULT), repository.lengthRange("xx_xx"));
    }

    @Test
    void aMissingSpreadFallsInTheMiddle() {
        assertEquals(0.5f, new SlideRepository.LengthRange(40, 40).position(10));
    }
}
