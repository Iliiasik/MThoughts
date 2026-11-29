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
    void aMissingSpreadFallsInTheMiddle() {
        assertEquals(0.5f, new SlideRepository.LengthRange(40, 40).position(10));
    }
}
