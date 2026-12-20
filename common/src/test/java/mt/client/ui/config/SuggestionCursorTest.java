package mt.client.ui.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuggestionCursorTest {

    @Test
    void theFirstSuggestionIsSelectedAtTheStart() {
        SuggestionCursor cursor = new SuggestionCursor();

        assertEquals(0, cursor.selected(5));
        assertEquals(-1, cursor.selected(0), "nothing to select in an empty list");
    }

    @Test
    void arrowsMoveTheSelectionAndStopAtBothEnds() {
        SuggestionCursor cursor = new SuggestionCursor();

        cursor.move(1, 3);
        assertEquals(1, cursor.selected(3));
        cursor.move(1, 3);
        cursor.move(1, 3);
        assertEquals(2, cursor.selected(3), "the last suggestion stays selected");
        cursor.move(-1, 3);
        assertEquals(1, cursor.selected(3));
        cursor.move(-5, 3);
        assertEquals(0, cursor.selected(3), "the first suggestion stays selected");
    }

    @Test
    void anEmptyListIgnoresTheArrows() {
        SuggestionCursor cursor = new SuggestionCursor();

        cursor.move(3, 0);
        assertEquals(0, cursor.selected(4));
    }

    @Test
    void aShorterListKeepsTheSelectionInside() {
        SuggestionCursor cursor = new SuggestionCursor();
        cursor.move(7, 10);

        assertEquals(2, cursor.selected(3));
        cursor.move(-1, 3);
        assertEquals(1, cursor.selected(3), "moving starts from the selection the player sees");
    }

    @Test
    void typingStartsAgainFromTheTop() {
        SuggestionCursor cursor = new SuggestionCursor();
        cursor.move(4, 10);
        cursor.scroll(10, 3);

        cursor.reset();

        assertEquals(0, cursor.selected(10));
        assertEquals(0, cursor.scroll(10, 3));
    }

    @Test
    void theListScrollsToKeepTheSelectionVisible() {
        SuggestionCursor cursor = new SuggestionCursor();

        cursor.move(6, 10);
        assertEquals(1, cursor.scroll(10, 6), "one row past the bottom scrolls by one");
        cursor.move(1, 10);
        assertEquals(2, cursor.scroll(10, 6), "the selection is the last visible row");
        cursor.move(-6, 10);
        assertEquals(1, cursor.scroll(10, 6), "the selection is the first visible row");
        cursor.move(3, 10);
        assertEquals(1, cursor.scroll(10, 6), "a visible selection does not move the list");
    }

    @Test
    void theWheelScrollsFreelyUntilTheNextArrow() {
        SuggestionCursor cursor = new SuggestionCursor();
        cursor.scrollBy(3);

        assertEquals(3, cursor.scroll(10, 6));
        assertEquals(3, cursor.scroll(10, 6), "drawing again does not pull the list back");
        cursor.move(1, 10);
        assertEquals(1, cursor.scroll(10, 6), "an arrow brings the selection back into view");
    }

    @Test
    void theWheelStillWorksAfterTheArrowsBroughtTheSelectionIntoView() {
        SuggestionCursor cursor = new SuggestionCursor();
        cursor.move(7, 10);
        cursor.scroll(10, 6);

        cursor.scrollBy(-2);

        assertEquals(0, cursor.scroll(10, 6), "the wheel is not pulled back to the selection");
    }

    @Test
    void typingForgetsAPendingJumpToTheSelection() {
        SuggestionCursor cursor = new SuggestionCursor();
        cursor.move(7, 10);
        cursor.reset();

        cursor.scrollBy(3);

        assertEquals(3, cursor.scroll(10, 6));
    }

    @Test
    void scrollStaysInsideTheList() {
        SuggestionCursor cursor = new SuggestionCursor();

        cursor.scrollBy(20);
        assertEquals(4, cursor.scroll(10, 6));
        cursor.scrollBy(-30);
        assertEquals(0, cursor.scroll(10, 6));
        cursor.scrollBy(5);
        assertEquals(0, cursor.scroll(3, 6), "a short list never scrolls");
    }
}
