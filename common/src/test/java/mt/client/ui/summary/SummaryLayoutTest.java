package mt.client.ui.summary;

import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SummaryLayoutTest {

    private static final int[][] GUI_SPACES = {
            {320, 240}, {426, 240}, {480, 270}, {640, 360}, {683, 384},
            {854, 480}, {960, 540}, {1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}
    };

    private static SummaryLayout at(int width, int height) {
        return at(width, height, MidnightThoughtsConfig.SUMMARY_SCALE_AUTO, SummaryLayout.View.PLANCHET);
    }

    private static SummaryLayout at(int width, int height, int maxScale) {
        return at(width, height, maxScale, SummaryLayout.View.PLANCHET);
    }

    private static SummaryLayout at(int width, int height, int maxScale, SummaryLayout.View view) {
        SummaryLayout layout = new SummaryLayout();
        layout.calculate(width, height, maxScale, view);
        return layout;
    }

    private static SummaryLayout book(int width, int height, int maxScale) {
        return at(width, height, maxScale, SummaryLayout.View.BOOK);
    }

    private static void inside(int from, int to, int x, int width, String what) {
        assertTrue(x >= from && x + width <= to, what + " leaves its page: " + x + ".." + (x + width)
                + " outside " + from + ".." + to);
    }

    @Test
    void themesPickTheirView() {
        assertEquals(SummaryLayout.View.BOOK, SummaryLayout.View.of("classic"));
        assertEquals(SummaryLayout.View.BOOK, SummaryLayout.View.of("magic"));
        assertEquals(SummaryLayout.View.PLANCHET, SummaryLayout.View.of("tech"));
        assertEquals(SummaryLayout.View.PLANCHET, SummaryLayout.View.of("vanilla"));
    }

    @Test
    void texelGridAddsUpExactly() {
        int content = SummaryConstants.INFO_TEXTURE_WIDTH - SummaryLayout.PAD * 2;
        assertEquals(content,
                SummaryConstants.CHIP_TEXTURE_WIDTH + SummaryLayout.GAP
                        + SummaryConstants.STATS_TABLE_TEXTURE_WIDTH,
                "chip column, gap and stats panel must fill the content width");

        int contentHeight = SummaryConstants.INFO_TEXTURE_HEIGHT - SummaryLayout.PAD * 2;
        assertEquals(contentHeight,
                SummaryConstants.BADGE_TEXTURE_HEIGHT + SummaryLayout.GAP
                        + SummaryConstants.STATS_TABLE_TEXTURE_HEIGHT + SummaryLayout.GAP
                        + SummaryConstants.ACHIEVEMENT_TEXTURE_SIZE,
                "badge, panel and achievement row must fill the content height");
    }

    @Test
    void bookSpineMatchesTheFrameArt() {
        int spineOnFrame = SummaryLayout.INFO_INSET + SummaryLayout.SPINE_X;
        assertEquals(124, spineOnFrame, "left side of the frame");
        assertEquals(125, SummaryConstants.FRAME_TEXTURE_WIDTH - spineOnFrame - SummaryLayout.SPINE_WIDTH,
                "right side of the frame");
        assertEquals(94, SummaryLayout.PAGE_WIDTH, "page width");
        assertEquals(2 * SummaryLayout.SPINE_X + SummaryLayout.SPINE_WIDTH,
                SummaryLayout.LEFT_PAGE_X + SummaryLayout.RIGHT_PAGE_X + SummaryLayout.PAGE_WIDTH,
                "the pages must mirror each other around the spine");
    }

    @Test
    void bookRightPageFillsTheHeightExactly() {
        assertEquals(SummaryConstants.INFO_TEXTURE_HEIGHT,
                SummaryLayout.PAD + SummaryLayout.BOOK_BADGE_HEIGHT + SummaryLayout.GAP
                        + SummaryConstants.CHIP_TEXTURE_HEIGHT + SummaryLayout.GAP
                        + SummaryConstants.STATS_TABLE_TEXTURE_HEIGHT + SummaryLayout.PAD,
                "day, headline and panel must fill the right page");
        assertEquals(24, SummaryLayout.BOOK_BADGE_HEIGHT, "two line badge");
    }

    @Test
    void bookKeepsEverythingOnItsPage() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = book(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                int leftFrom = layout.infoX() + layout.s(SummaryLayout.LEFT_PAGE_X);
                int leftTo = leftFrom + layout.s(SummaryLayout.PAGE_WIDTH);
                int rightFrom = layout.infoX() + layout.s(SummaryLayout.RIGHT_PAGE_X);
                int rightTo = rightFrom + layout.s(SummaryLayout.PAGE_WIDTH);
                int spineFrom = layout.infoX() + layout.s(SummaryLayout.SPINE_X);
                int spineTo = spineFrom + layout.s(SummaryLayout.SPINE_WIDTH);
                assertTrue(leftTo < spineFrom && rightFrom > spineTo, "pages touch the spine" + at);

                inside(leftFrom, leftTo, layout.headX(), layout.headSize(), "head" + at);
                inside(leftFrom, leftTo, layout.clockX(), layout.clockWidth(), "clock" + at);
                inside(leftFrom, leftTo, layout.achievementsX(),
                        layout.achievementRowWidth(), "achievement slots" + at);
                inside(rightFrom, rightTo, layout.badgeAreaX(), layout.badgeAreaWidth(), "badge" + at);
                inside(rightFrom, rightTo, layout.chipX(), layout.chipWidth(), "chip" + at);
                inside(rightFrom, rightTo, layout.panelX(), layout.panelWidth(), "panel" + at);
            }
        }
    }

    @Test
    void bookStacksTheRightPageWithoutOverlap() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = book(space[0], space[1], MidnightThoughtsConfig.SUMMARY_SCALE_AUTO);
            String at = " at " + space[0] + "x" + space[1];
            int gap = layout.s(SummaryLayout.GAP);

            assertEquals(layout.contentY(), layout.chipY(), "the day opens the page" + at);
            assertEquals(layout.chipY() + layout.chipHeight() + gap, layout.badgeAreaY(), "headline under the day" + at);
            assertEquals(layout.badgeHeight(SummaryLayout.BOOK_BADGE_LINES), layout.badgeAreaHeight(),
                    "the headline area holds two lines" + at);
            assertEquals(layout.badgeAreaY() + layout.badgeAreaHeight() + gap, layout.panelY(), "panel under the headline" + at);
            assertEquals(layout.contentY() + layout.contentHeight(), layout.panelY() + layout.panelHeight(),
                    "panel must end flush with the page" + at);
            assertEquals(layout.badgeAreaX(), layout.chipX(), "the day spans the page like the headline" + at);
            assertEquals(layout.badgeAreaWidth(), layout.chipWidth(), "the day spans the page like the headline" + at);
        }
    }

    @Test
    void bookUnderlineSitsHalfwayBetweenHeadlineAndTable() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = book(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                int headlineBottom = layout.badgeAreaY() + layout.s(SummaryLayout.BADGE_LINE_STEP + SummaryLayout.GLYPH_HEIGHT);
                int above = layout.underlineY() - headlineBottom;
                int below = layout.tableRowY(0) - (layout.underlineY() + layout.s(SummaryConstants.UNDERLINE_TEXTURE_HEIGHT));

                assertEquals(above, below, "underline must split the gap evenly" + at);
                assertTrue(above >= layout.s(SummaryLayout.GAP), "underline crowds the text" + at);
            }
        }
    }

    @Test
    void bookLeavesRoomForTheClockBetweenHeadAndSeals() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = book(space[0], space[1], MidnightThoughtsConfig.SUMMARY_SCALE_AUTO);
            String at = " at " + space[0] + "x" + space[1];
            int headBottom = layout.headY() + layout.headSize();

            assertEquals(layout.infoY() + layout.s(SummaryLayout.BOOK_HEAD_Y), layout.headY(),
                    "the head must stay inside the frame drawn on info" + at);
            assertEquals(layout.contentY() + layout.contentHeight(), layout.achievementsY() + layout.achievementSize(),
                    "seals must end flush with the page" + at);
            assertTrue(layout.achievementsY() - headBottom >= layout.s(42), "less than 42 texels for the clock" + at);
        }
    }

    @Test
    void bookCentersTheClockBetweenHeadAndSeals() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = book(space[0], space[1], MidnightThoughtsConfig.SUMMARY_SCALE_AUTO);
            String at = " at " + space[0] + "x" + space[1];
            int above = layout.clockY() - (layout.headY() + layout.headSize());
            int below = layout.achievementsY() - (layout.clockY() + layout.clockHeight());

            assertEquals(layout.s(SummaryConstants.BOOK_CLOCK_TEXTURE_WIDTH), layout.clockWidth(), "clock width" + at);
            assertEquals(layout.s(SummaryConstants.CLOCK_TEXTURE_HEIGHT), layout.clockHeight(), "clock height" + at);
            assertTrue(Math.abs(above - below) <= layout.s(1), "clock must sit in the middle" + at);
            assertTrue(above > 0, "clock touches the head" + at);
        }
    }

    @Test
    void bookSealsFillFixedSlotsFromTheLeft() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = book(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                int first = layout.infoX() + layout.s(7);
                assertEquals(first, layout.achievementsX(), "seals must start in the first slot" + at);
                assertEquals(layout.infoY() + layout.s(130), layout.achievementsY(), "slot row" + at);
            }
        }
    }

    @Test
    void bookCentersHeadChipAndSealsOnTheirPages() {
        SummaryLayout layout = book(1920, 1080, MidnightThoughtsConfig.SUMMARY_SCALE_AUTO);
        int leftCenter2 = 2 * (layout.infoX() + layout.s(SummaryLayout.LEFT_PAGE_X)) + layout.s(SummaryLayout.PAGE_WIDTH);
        int rightCenter2 = 2 * (layout.infoX() + layout.s(SummaryLayout.RIGHT_PAGE_X)) + layout.s(SummaryLayout.PAGE_WIDTH);

        assertEquals(leftCenter2, 2 * layout.headX() + layout.headSize(), "head");
        assertEquals(rightCenter2, 2 * layout.chipX() + layout.chipWidth(), "chip");
        assertEquals(leftCenter2, 2 * layout.clockX() + layout.clockWidth(), "clock");
        assertEquals(leftCenter2, 2 * layout.achievementsX()
                + layout.achievementRowWidth(), "full row of seals");
    }

    @Test
    void bookTableStaysInsideTheNarrowPanel() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = book(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                int pad = layout.s(SummaryLayout.BOOK_TABLE_PAD_X);

                assertEquals(layout.panelX() + pad, layout.tableTextLeft(), "left pad" + at);
                assertEquals(layout.panelX() + layout.panelWidth() - pad, layout.tableTextRight(), "right pad" + at);
                assertEquals(layout.panelY() + layout.s(SummaryLayout.BOOK_TABLE_PAD_Y), layout.tableRowY(0), "top pad" + at);
                assertTrue(layout.tableRowY(SummaryLayout.TABLE_ROWS - 1) + layout.s(SummaryLayout.GLYPH_HEIGHT) <= layout.panelY() + layout.panelHeight(),
                        "last row leaves the page" + at);
            }
        }
    }

    @Test
    void scaleIsAlwaysAWholeNumberAndAtLeastOne() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            assertTrue(layout.scale >= 1, "scale fell below one at " + space[0] + "x" + space[1]);
            assertEquals(layout.scale, (int) layout.textScale(),
                    "text scale must match the texel scale at " + space[0] + "x" + space[1]);
        }
    }

    @Test
    void everythingStaysOnScreen() {
        for (int[] space : GUI_SPACES) {
            int width = space[0];
            int height = space[1];
            SummaryLayout layout = at(width, height);
            String at = " at " + width + "x" + height;

            assertTrue(layout.frameX >= 0, "frame starts off screen" + at);
            assertTrue(layout.frameY >= 0, "frame starts above the screen" + at);
            assertTrue(layout.frameX + layout.frameWidth() <= width, "frame overflows right" + at);
            assertTrue(layout.controlRowY() + layout.buttonSize() <= height,
                    "control row overflows the bottom" + at);
        }
    }

    @Test
    void fixedScaleNeverExceedsWhatAutoFits() {
        for (int[] space : GUI_SPACES) {
            int fits = at(space[0], space[1]).scale;
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                assertEquals(Math.min(cap, fits), at(space[0], space[1], cap).scale,
                        "cap " + cap + " at " + space[0] + "x" + space[1]);
            }
        }
    }

    @Test
    void scaleOfOneFollowsTheGuiScale() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1], 1);
            assertEquals(1, layout.scale, "1x must stay 1x at " + space[0] + "x" + space[1]);
            assertEquals(SummaryConstants.FRAME_TEXTURE_WIDTH, layout.frameWidth());
        }
    }

    @Test
    void everyFixedScaleStaysOnScreenAndCentered() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = at(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;

                assertTrue(layout.frameX >= 0 && layout.frameY >= 0, "frame starts off screen" + at);
                assertTrue(layout.frameX + layout.frameWidth() <= space[0], "frame overflows right" + at);
                assertTrue(layout.controlRowY() + layout.buttonSize() <= space[1], "control row overflows" + at);
                int right = space[0] - (layout.frameX + layout.frameWidth());
                assertTrue(Math.abs(layout.frameX - right) <= 1, "frame is off center" + at);
            }
        }
    }

    @Test
    void autoPicksTheLargestScaleThatFits() {
        int[][] spaces = {{320, 240}, {1920, 1080}, {3840, 2160}, {300, 900}, {530, 1400}, {560, 1400}, {1200, 700}};
        int tall = SummaryConstants.FRAME_TEXTURE_HEIGHT + SummaryLayout.BUTTON_GAP + SummaryLayout.CONTROL_ROW;
        for (int[] space : spaces) {
            SummaryLayout layout = at(space[0], space[1]);
            String at = " at " + space[0] + "x" + space[1];
            int next = layout.scale + 1;
            boolean nextFits = SummaryConstants.FRAME_TEXTURE_WIDTH * next <= space[0] - SummaryLayout.SCREEN_MARGIN
                    && tall * next <= space[1];
            assertFalse(nextFits, "a bigger scale would still fit" + at);
            if (layout.scale > 1) {
                assertTrue(layout.frameWidth() <= space[0] - SummaryLayout.SCREEN_MARGIN, "too wide" + at);
                assertTrue(layout.s(tall) <= space[1], "too tall" + at);
            }
        }
        assertEquals(1, at(300, 900).scale, "a narrow screen limits the scale by width");
        assertEquals(2, at(560, 1400).scale);
        assertEquals(1, at(530, 1400).scale, "the side margin counts");
        assertEquals(2, at(540, 436).scale, "an exact fit is a fit");
    }

    @Test
    void frameIsCenteredVertically() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            int top = layout.frameY;
            int bottom = space[1] - (layout.controlRowY() + layout.buttonSize());
            assertTrue(Math.abs(top - bottom) <= 1, "summary is off center at " + space[0] + "x" + space[1]);
        }
    }

    @Test
    void infoSitsInsideTheFrameAndButtonsBelowIt() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            String at = " at " + space[0] + "x" + space[1];
            int inset = layout.s(SummaryLayout.INFO_INSET);
            assertEquals(layout.frameX + inset, layout.infoX(), "info x" + at);
            assertEquals(layout.frameY + inset, layout.infoY(), "info y" + at);
            assertTrue(layout.infoX() + layout.s(SummaryConstants.INFO_TEXTURE_WIDTH) <= layout.frameX + layout.frameWidth(),
                    "info leaves the frame" + at);
            assertTrue(layout.controlRowY() >= layout.frameY + layout.frameHeight(), "buttons overlap the frame" + at);
        }
    }

    @Test
    void frameIsCenteredHorizontally() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            int left = layout.frameX;
            int right = space[0] - (layout.frameX + layout.frameWidth());
            assertTrue(Math.abs(left - right) <= 1,
                    "frame is off center at " + space[0] + "x" + space[1]);
        }
    }

    @Test
    void planchetPanelAndAchievementsStayInsideTheContent() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            String at = " at " + space[0] + "x" + space[1];

            assertEquals(layout.contentX() + layout.contentWidth(),
                    layout.panelX() + layout.panelWidth(),
                    "stats panel must end flush with the content" + at);
            assertEquals(layout.contentY() + layout.contentHeight(),
                    layout.achievementsY() + layout.achievementSize(),
                    "achievement row must end flush with the content" + at);
            assertEquals(layout.panelY() + layout.panelHeight() + layout.s(SummaryLayout.GAP), layout.achievementsY(),
                    "achievement row sits one gap under the panel" + at);
            assertTrue(layout.achievementRowWidth() <= layout.panelWidth(),
                    "achievement row is wider than the panel" + at);
        }
    }

    @Test
    void planchetChipSitsUnderTheHead() {
        for (int[] space : GUI_SPACES) {
            SummaryLayout layout = at(space[0], space[1]);
            String at = " at " + space[0] + "x" + space[1];

            int headBottom = layout.headY() + layout.headSize();

            assertEquals(layout.contentX(), layout.headX(), "head starts the column" + at);
            assertEquals(layout.panelY(), layout.headY(), "head and panel share the top" + at);
            assertEquals(headBottom + layout.s(SummaryLayout.CHIP_GAP), layout.chipY(),
                    "the chip must sit one gap below the head" + at);
        }
    }

    @Test
    void planchetClockFillsTheColumnUnderTheChip() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = at(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;

                assertEquals(layout.contentX(), layout.clockX(), "clock starts the column" + at);
                assertEquals(layout.chipWidth(), layout.clockWidth(), "clock is as wide as the chip" + at);
                assertEquals(layout.s(SummaryConstants.CLOCK_TEXTURE_HEIGHT), layout.clockHeight(), "clock height" + at);
                assertEquals(layout.chipY() + layout.chipHeight() + layout.s(SummaryLayout.CHIP_GAP), layout.clockY(),
                        "clock sits one gap under the chip" + at);
                assertEquals(layout.contentY() + layout.contentHeight(), layout.clockY() + layout.clockHeight(),
                        "clock ends flush with the content" + at);
                assertTrue(layout.clockX() + layout.clockWidth() < layout.panelX(), "clock runs into the panel" + at);
            }
        }
    }

    @Test
    void planchetSlotsAreFixedAndTheFullRowIsCenteredUnderThePanel() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = at(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                assertEquals(layout.infoX() + layout.s(99), layout.achievementsX(), "first slot" + at);
                assertEquals(2 * layout.panelX() + layout.panelWidth(),
                        2 * layout.achievementsX() + layout.achievementRowWidth(),
                        "the full row is off center" + at);
            }
        }
    }

    @Test
    void planchetBadgeTakesTheWholeContentWidth() {
        SummaryLayout layout = at(1920, 1080);
        assertEquals(layout.contentX(), layout.badgeAreaX());
        assertEquals(layout.contentWidth(), layout.badgeAreaWidth());
        assertEquals(1, layout.badgeLines());
        assertEquals(layout.s(SummaryConstants.BADGE_TEXTURE_HEIGHT), layout.badgeAreaHeight());
    }

    @Test
    void tableRowsAreCenteredInThePanel() {
        int lineHeight = 9;
        int block = (SummaryLayout.TABLE_ROWS - 1) * SummaryLayout.TABLE_ROW_STEP + lineHeight;
        assertEquals(SummaryConstants.STATS_TABLE_TEXTURE_HEIGHT, SummaryLayout.TABLE_PAD_Y * 2 + block,
                "the rows must leave the same space above and below");
    }

    @Test
    void planchetTableStaysInsideThePanelAtEveryScale() {
        for (int[] space : GUI_SPACES) {
            for (int cap = 1; cap <= MidnightThoughtsConfig.SUMMARY_SCALE_MAX; cap++) {
                SummaryLayout layout = at(space[0], space[1], cap);
                String at = " at " + space[0] + "x" + space[1] + " cap " + cap;
                int top = layout.panelY();
                int bottom = top + layout.panelHeight();

                assertEquals(layout.panelX() + layout.s(SummaryLayout.TABLE_PAD_X), layout.tableTextLeft(), "left pad" + at);
                assertEquals(layout.panelX() + layout.panelWidth() - layout.s(SummaryLayout.TABLE_PAD_X),
                        layout.tableTextRight(), "right pad" + at);
                assertEquals(top + layout.s(SummaryLayout.TABLE_PAD_Y), layout.tableRowY(0), "top pad" + at);
                assertEquals(bottom - layout.s(SummaryLayout.TABLE_PAD_Y),
                        layout.tableRowY(SummaryLayout.TABLE_ROWS - 1) + layout.s(9), "bottom pad" + at);
            }
        }
    }

    @Test
    void calculateIsIdempotent() {
        SummaryLayout layout = at(960, 540);
        int scale = layout.scale;
        int x = layout.frameX;
        int y = layout.frameY;

        layout.calculate(960, 540, MidnightThoughtsConfig.SUMMARY_SCALE_AUTO, SummaryLayout.View.PLANCHET);

        assertEquals(scale, layout.scale);
        assertEquals(x, layout.frameX);
        assertEquals(y, layout.frameY);
    }
}
