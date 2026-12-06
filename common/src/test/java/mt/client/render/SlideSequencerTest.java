package mt.client.render;

import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlideSequencerTest {

    private static final int DURATION = 4000;
    private static final int FADE_OUT = 300;
    private static final int FADE_IN = 500;

    private static final class Deck implements SlideSequencer.Source {
        final List<Slide> dealt = new ArrayList<>();

        @Override
        public Slide next() {
            Slide slide = Slide.of("slide " + dealt.size(), SlideCategory.FACT);
            dealt.add(slide);
            return slide;
        }

        @Override
        public int durationMs(Slide slide) {
            return DURATION;
        }

        @Override
        public int fadeOutMs() {
            return FADE_OUT;
        }

        @Override
        public int fadeInMs() {
            return FADE_IN;
        }
    }

    @Test
    void startsHiddenAndShowsTheFirstSlideOnStart() {
        Deck deck = new Deck();
        SlideSequencer slides = new SlideSequencer(deck);
        assertFalse(slides.active());
        assertEquals(0f, slides.progress(0));

        slides.start(1000);
        assertTrue(slides.active());
        assertSame(deck.dealt.get(0), slides.current());
        assertEquals(2, deck.dealt.size(), "the next slide is picked in advance");
        assertEquals(1f, slides.incomingAlpha());
        assertEquals(0f, slides.outgoingAlpha());
        assertNull(slides.outgoing());
    }

    @Test
    void progressFillsOverTheSlideDuration() {
        SlideSequencer slides = new SlideSequencer(new Deck());
        slides.start(1000);
        assertEquals(0f, slides.progress(1000));
        assertEquals(0.5f, slides.progress(1000 + DURATION / 2), 1e-4f);
        assertEquals(1f, slides.progress(1000 + DURATION * 3), "progress never overshoots");
    }

    @Test
    void slideStaysUntilItsTimeIsUp() {
        Deck deck = new Deck();
        SlideSequencer slides = new SlideSequencer(deck);
        slides.start(0);
        slides.update(DURATION - 1);
        assertSame(deck.dealt.get(0), slides.current());
        assertNull(slides.outgoing());
    }

    @Test
    void crossFadesToThePreparedSlide() {
        Deck deck = new Deck();
        SlideSequencer slides = new SlideSequencer(deck);
        slides.start(0);
        slides.update(DURATION);

        assertSame(deck.dealt.get(0), slides.outgoing());
        assertSame(deck.dealt.get(1), slides.current());
        assertEquals(0f, slides.progress(DURATION), "the bar waits during the fade");

        slides.update(DURATION + FADE_OUT / 2);
        assertTrue(slides.outgoingAlpha() > 0f && slides.outgoingAlpha() < 1f, "old slide fades out first");
        assertEquals(0f, slides.incomingAlpha(), "new slide waits for the old one");

        slides.update(DURATION + FADE_OUT + FADE_IN / 2);
        assertEquals(0f, slides.outgoingAlpha());
        assertTrue(slides.incomingAlpha() > 0f && slides.incomingAlpha() < 1f);
    }

    @Test
    void afterTheFadeTheNewSlideStartsItsOwnTimer() {
        Deck deck = new Deck();
        SlideSequencer slides = new SlideSequencer(deck);
        slides.start(0);
        slides.update(DURATION);
        long shown = DURATION + FADE_OUT + FADE_IN;
        slides.update(shown);

        assertNull(slides.outgoing());
        assertEquals(1f, slides.incomingAlpha());
        assertEquals(0f, slides.progress(shown));
        slides.update(shown + DURATION - 1);
        assertSame(deck.dealt.get(1), slides.current(), "full time for the new slide");
    }

    @Test
    void neverAlphaOutsideTheUnitRange() {
        SlideSequencer slides = new SlideSequencer(new Deck());
        slides.start(0);
        for (long time = 0; time < DURATION * 6L; time += 7) {
            slides.update(time);
            assertTrue(slides.incomingAlpha() >= 0f && slides.incomingAlpha() <= 1f, "incoming at " + time);
            assertTrue(slides.outgoingAlpha() >= 0f && slides.outgoingAlpha() <= 1f, "outgoing at " + time);
            assertTrue(slides.progress(time) >= 0f && slides.progress(time) <= 1f, "progress at " + time);
        }
    }

    @Test
    void stopClearsEverything() {
        SlideSequencer slides = new SlideSequencer(new Deck());
        slides.start(0);
        slides.update(DURATION);
        slides.stop();

        assertFalse(slides.active());
        assertNull(slides.current());
        assertNull(slides.outgoing());
        assertEquals(0f, slides.incomingAlpha());
        assertEquals(0f, slides.outgoingAlpha());
        slides.update(DURATION * 10L);
        assertNull(slides.current(), "a stopped sequencer stays quiet");
    }

    @Test
    void restartDealsAFreshPair() {
        Deck deck = new Deck();
        SlideSequencer slides = new SlideSequencer(deck);
        slides.start(0);
        slides.start(100);
        assertSame(deck.dealt.get(2), slides.current());
        assertEquals(0f, slides.progress(100));
    }
}
