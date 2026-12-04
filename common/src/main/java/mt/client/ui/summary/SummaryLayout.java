package mt.client.ui.summary;

public final class SummaryLayout {

    public enum View {
        BOOK, PLANCHET;

        public static View of(String theme) {
            return "classic".equals(theme) || "magic".equals(theme) ? BOOK : PLANCHET;
        }
    }

    public static final int INFO_INSET = 20;
    public static final int PAD = 6;
    public static final int GAP = 6;
    public static final int CHIP_GAP = 4;
    public static final int HEAD = 64;
    public static final int ACHIEVEMENT_GAP = 10;
    public static final int ACHIEVEMENT_COUNT = 3;
    public static final int BUTTON_GAP = 2;
    public static final int SCREEN_MARGIN = 20;
    public static final int TABLE_PAD_X = 10;
    public static final int BOOK_TABLE_PAD_X = 4;
    public static final int TABLE_PAD_Y = 12;
    public static final int BOOK_TABLE_PAD_Y = 11;
    public static final int TABLE_ROW_STEP = 13;
    public static final int TABLE_ROWS = 6;
    public static final int TABLE_MIN_GAP = 6;
    public static final int BADGE_LINE_STEP = 10;
    public static final int GLYPH_HEIGHT = 8;
    public static final int LEADER_STEP = 3;
    public static final int LEADER_GAP = 2;
    public static final int LEADER_ROW = 6;

    public static final int SPINE_X = 104;
    public static final int SPINE_WIDTH = 11;
    public static final int SPINE_MARGIN = 4;
    public static final int PAGE_WIDTH = SPINE_X - SPINE_MARGIN - PAD;
    public static final int LEFT_PAGE_X = PAD;
    public static final int RIGHT_PAGE_X = SPINE_X + SPINE_WIDTH + SPINE_MARGIN;
    public static final int BOOK_HEAD_Y = 9;
    public static final int BOOK_BADGE_LINES = 2;
    public static final int BOOK_BADGE_HEIGHT =
            SummaryConstants.BADGE_TEXTURE_HEIGHT + (BOOK_BADGE_LINES - 1) * BADGE_LINE_STEP;

    public static final int CONTROL_ROW = SummaryConstants.BUTTON_TEXTURE_SIZE;

    private static final int TOTAL_HEIGHT =
            SummaryConstants.FRAME_TEXTURE_HEIGHT + BUTTON_GAP + CONTROL_ROW;
    private static final int COLUMNS_Y = PAD + SummaryConstants.BADGE_TEXTURE_HEIGHT + GAP;
    private static final int BOOK_CHIP_Y = PAD;
    private static final int BOOK_BADGE_Y = BOOK_CHIP_Y + SummaryConstants.CHIP_TEXTURE_HEIGHT + GAP;
    private static final int BOOK_PANEL_Y = BOOK_BADGE_Y + BOOK_BADGE_HEIGHT + GAP;
    private static final int BOOK_HEADLINE_BOTTOM =
            BOOK_BADGE_Y + (BOOK_BADGE_LINES - 1) * BADGE_LINE_STEP + GLYPH_HEIGHT;
    private static final int BOOK_UNDERLINE_Y = (BOOK_HEADLINE_BOTTOM + BOOK_PANEL_Y + BOOK_TABLE_PAD_Y
            - SummaryConstants.UNDERLINE_TEXTURE_HEIGHT) / 2;
    private static final int ACHIEVEMENTS_Y =
            SummaryConstants.INFO_TEXTURE_HEIGHT - PAD - SummaryConstants.ACHIEVEMENT_TEXTURE_SIZE;
    private static final int BOOK_CLOCK_Y =
            BOOK_HEAD_Y + HEAD + (ACHIEVEMENTS_Y - BOOK_HEAD_Y - HEAD - SummaryConstants.CLOCK_TEXTURE_HEIGHT) / 2;

    public int scale = 1;
    public int frameX;
    public int frameY;
    private View view = View.PLANCHET;

    public void calculate(int screenWidth, int screenHeight, int maxScale, View view) {
        int k = 1;
        while ((maxScale <= 0 || k < maxScale)
                && SummaryConstants.FRAME_TEXTURE_WIDTH * (k + 1) <= screenWidth - SCREEN_MARGIN
                && TOTAL_HEIGHT * (k + 1) <= screenHeight) {
            k++;
        }
        scale = k;
        frameX = (screenWidth - s(SummaryConstants.FRAME_TEXTURE_WIDTH)) / 2;
        frameY = (screenHeight - s(TOTAL_HEIGHT)) / 2;
        this.view = view;
    }

    public boolean book() {
        return view == View.BOOK;
    }

    public int s(int texels) {
        return texels * scale;
    }

    public float textScale() {
        return scale;
    }

    public int frameWidth() {
        return s(SummaryConstants.FRAME_TEXTURE_WIDTH);
    }

    public int frameHeight() {
        return s(SummaryConstants.FRAME_TEXTURE_HEIGHT);
    }

    public int infoX() {
        return frameX + s(INFO_INSET);
    }

    public int infoY() {
        return frameY + s(INFO_INSET);
    }

    private int x(int texels) {
        return infoX() + s(texels);
    }

    private int y(int texels) {
        return infoY() + s(texels);
    }

    public int contentX() {
        return x(PAD);
    }

    public int contentY() {
        return y(PAD);
    }

    public int contentWidth() {
        return s(SummaryConstants.INFO_TEXTURE_WIDTH - PAD * 2);
    }

    public int contentHeight() {
        return s(SummaryConstants.INFO_TEXTURE_HEIGHT - PAD * 2);
    }

    public int badgeAreaX() {
        return book() ? x(RIGHT_PAGE_X) : contentX();
    }

    public int badgeAreaY() {
        return book() ? y(BOOK_BADGE_Y) : contentY();
    }

    public int badgeAreaWidth() {
        return book() ? s(PAGE_WIDTH) : contentWidth();
    }

    public int badgeAreaHeight() {
        return s(book() ? BOOK_BADGE_HEIGHT : SummaryConstants.BADGE_TEXTURE_HEIGHT);
    }

    public int badgeLines() {
        return book() ? BOOK_BADGE_LINES : 1;
    }

    public int badgeHeight(int lines) {
        return s(SummaryConstants.BADGE_TEXTURE_HEIGHT + (lines - 1) * BADGE_LINE_STEP);
    }

    public int headlineBottom() {
        return y(BOOK_HEADLINE_BOTTOM);
    }

    public int underlineY() {
        return y(BOOK_UNDERLINE_Y);
    }

    public int headSize() {
        return s(HEAD);
    }

    public int headX() {
        return book() ? x(LEFT_PAGE_X + (PAGE_WIDTH - HEAD) / 2) : contentX();
    }

    public int headY() {
        return book() ? y(BOOK_HEAD_Y) : y(COLUMNS_Y);
    }

    public int chipWidth() {
        return s(book() ? PAGE_WIDTH : SummaryConstants.CHIP_TEXTURE_WIDTH);
    }

    public int chipHeight() {
        return s(SummaryConstants.CHIP_TEXTURE_HEIGHT);
    }

    public int chipX() {
        return book() ? x(RIGHT_PAGE_X) : contentX();
    }

    public int chipY() {
        return book() ? y(BOOK_CHIP_Y) : headY() + s(HEAD + CHIP_GAP);
    }

    public int clockWidth() {
        return s(book() ? SummaryConstants.BOOK_CLOCK_TEXTURE_WIDTH : SummaryConstants.PLANCHET_CLOCK_TEXTURE_WIDTH);
    }

    public int clockHeight() {
        return s(SummaryConstants.CLOCK_TEXTURE_HEIGHT);
    }

    public int clockX() {
        return book() ? x(LEFT_PAGE_X + (PAGE_WIDTH - SummaryConstants.BOOK_CLOCK_TEXTURE_WIDTH) / 2) : contentX();
    }

    public int clockY() {
        return book() ? y(BOOK_CLOCK_Y) : chipY() + chipHeight() + s(CHIP_GAP);
    }

    public int panelX() {
        return book() ? x(RIGHT_PAGE_X) : contentX() + s(SummaryConstants.CHIP_TEXTURE_WIDTH + GAP);
    }

    public int panelY() {
        return book() ? y(BOOK_PANEL_Y) : y(COLUMNS_Y);
    }

    public int panelWidth() {
        return s(book() ? PAGE_WIDTH : SummaryConstants.STATS_TABLE_TEXTURE_WIDTH);
    }

    public int panelHeight() {
        return s(SummaryConstants.STATS_TABLE_TEXTURE_HEIGHT);
    }

    public int achievementsY() {
        return y(ACHIEVEMENTS_Y);
    }

    public int achievementsX(int count) {
        if (book()) return x(LEFT_PAGE_X) + (s(PAGE_WIDTH) - achievementRowWidth(ACHIEVEMENT_COUNT)) / 2;
        return panelX() + (panelWidth() - achievementRowWidth(count)) / 2;
    }

    public int achievementSize() {
        return s(SummaryConstants.ACHIEVEMENT_TEXTURE_SIZE);
    }

    public int achievementRowWidth(int count) {
        if (count <= 0) return 0;
        return count * achievementSize() + (count - 1) * s(ACHIEVEMENT_GAP);
    }

    private int tablePadX() {
        return s(book() ? BOOK_TABLE_PAD_X : TABLE_PAD_X);
    }

    public int tableTextLeft() {
        return panelX() + tablePadX();
    }

    public int tableTextRight() {
        return panelX() + panelWidth() - tablePadX();
    }

    public int tableRowY(int row) {
        return panelY() + s((book() ? BOOK_TABLE_PAD_Y : TABLE_PAD_Y) + row * TABLE_ROW_STEP);
    }

    public int controlRowY() {
        return frameY + frameHeight() + s(BUTTON_GAP);
    }

    public int buttonSize() {
        return s(SummaryConstants.BUTTON_TEXTURE_SIZE);
    }
}
