package mt.client.ui.summary;

import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.Font;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadlineFitTest {

    private static final int GLYPH = 6;

    private static final Font FONT = new Font(location -> null, false) {
        private final StringSplitter splitter = new StringSplitter((codePoint, style) -> GLYPH);

        @Override
        public int width(String text) {
            return text.length() * GLYPH;
        }

        @Override
        public @NotNull StringSplitter getSplitter() {
            return splitter;
        }
    };

    private static List<String> fit(String text, int chars, int lines) {
        return FrameRenderer.fit(FONT, text, chars * GLYPH, lines);
    }

    @Test
    void shortHeadlineStaysOnOneLine() {
        assertEquals(List.of("Since you last slept"), fit("Since you last slept", 30, 2));
    }

    @Test
    void longHeadlineBreaksBetweenWords() {
        List<String> lines = fit("Since you last slept, you have", 22, 2);
        assertEquals(2, lines.size());
        assertTrue(lines.getFirst().strip().endsWith(","), "the break must fall between words: " + lines);
        assertEquals("you have", lines.get(1));
    }

    @Test
    void textBeyondTheLastLineEndsWithAnEllipsis() {
        List<String> lines = fit("one two three four five six seven eight nine ten", 12, 2);
        assertEquals(2, lines.size());
        assertTrue(lines.get(1).endsWith("..."), "the last line must show it was cut: " + lines);
        for (String line : lines) assertTrue(line.length() <= 12, "line wider than the badge: " + line);
    }

    @Test
    void oneLineBadgeTruncatesInsteadOfWrapping() {
        List<String> lines = fit("Since you last slept, you have", 10, 1);
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().endsWith("..."));
    }

    @Test
    void aSingleHugeWordNeverOverflows() {
        List<String> lines = fit("Supercalifragilisticexpialidocious", 10, 2);
        for (String line : lines) assertTrue(line.length() <= 10, "line wider than the badge: " + line);
    }
}
