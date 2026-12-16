package mt.client.ui.summary;

import mt.client.ui.engine.RenderUtils;
import mt.client.util.NumberFormatter;
import mt.network.packet.DailySummaryPacket;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class CardText {
    private final int frameX;
    private final int frameY;
    private final int scale;
    private final boolean book;

    final List<String> headline;
    final int headlineWidth;
    final String day;
    final int dayWidth;
    final int[] values;
    final String[] finals;
    final int[] finalWidths;
    final String[] labels;
    final int[] labelWidths;
    final int[][] dots;

    private CardText(Font font, SummaryLayout layout, DailySummaryPacket.PlayerDailySummary card, Component title) {
        frameX = layout.frameX;
        frameY = layout.frameY;
        scale = layout.scale;
        book = layout.book();
        float textScale = layout.textScale();

        headline = FrameRenderer.fit(font, title.getString(), FrameRenderer.badgeTextWidth(layout), layout.badgeLines());
        int widest = 0;
        for (String line : headline) widest = Math.max(widest, RenderUtils.scaledWidth(font, line, textScale));
        headlineWidth = widest;

        String dayText = Component.translatable("midnightthoughts.summary.days",
                NumberFormatter.formatLargeNumber(card.day())).getString();
        int inset = layout.s(SummaryConstants.CHIP_INSET);
        day = RenderUtils.truncateWithEllipsis(font, dayText,
                Math.max(1, Math.round((layout.chipWidth() - inset * 2) / textScale)));
        dayWidth = RenderUtils.scaledWidth(font, day, textScale);

        values = StatsPanelRenderer.values(card);
        int rows = SummaryLayout.TABLE_ROWS;
        finals = new String[rows];
        finalWidths = new int[rows];
        labels = new String[rows];
        labelWidths = new int[rows];
        dots = new int[rows][];
        int left = layout.tableTextLeft();
        int right = layout.tableTextRight();
        for (int row = 0; row < rows; row++) {
            finals[row] = NumberFormatter.formatLargeNumber(values[row]);
            finalWidths[row] = RenderUtils.scaledWidth(font, finals[row], textScale);
            labels[row] = StatsPanelRenderer.label(font, layout, row, finalWidths[row]);
            labelWidths[row] = RenderUtils.scaledWidth(font, labels[row], textScale);
            dots[row] = StatsPanelRenderer.leaderDots(left + labelWidths[row], right - finalWidths[row], scale);
        }
    }

    public static CardText of(Font font, SummaryLayout layout, DailySummaryPacket.PlayerDailySummary card, Component title) {
        return new CardText(font, layout, card, title);
    }

    public boolean fits(SummaryLayout layout) {
        return frameX == layout.frameX && frameY == layout.frameY && scale == layout.scale && book == layout.book();
    }
}
