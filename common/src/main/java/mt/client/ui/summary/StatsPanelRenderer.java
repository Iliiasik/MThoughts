package mt.client.ui.summary;

import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import mt.client.util.NumberFormatter;
import mt.network.packet.DailySummaryPacket;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class StatsPanelRenderer {

    private static final String[] TABLE_KEYS = {
            "midnightthoughts.summary.table.blocks",
            "midnightthoughts.summary.table.distance",
            "midnightthoughts.summary.table.mobs",
            "midnightthoughts.summary.table.deaths",
            "midnightthoughts.summary.table.jumps",
            "midnightthoughts.summary.table.damage"
    };

    private static final float LEADER_ALPHA = 0.6f;
    static final long COUNT_BASE_MS = 500;
    static final long COUNT_PER_DECADE_MS = 200;
    static final long COUNT_MAX_MS = 2000;

    private StatsPanelRenderer() {}

    public static void render(GuiGraphics context, Font font, DailySummaryPacket.PlayerDailySummary player,
                              SummaryLayout layout, float fadeAlpha, long countElapsed) {
        int x = layout.panelX();
        int y = layout.panelY();
        int width = layout.panelWidth();
        int height = layout.panelHeight();

        if (!layout.book()) {
            RenderHelper.blitTexture(context, SummaryConstants.getStatsTableTexture(),
                    x, y, width, height, fadeAlpha);
        }
        int[] values = values(player);
        renderTable(context, font, values, counted(values, countElapsed), layout, fadeAlpha);
    }

    private static void renderTable(GuiGraphics context, Font font, int[] values, int[] shown,
                                    SummaryLayout layout, float fadeAlpha) {
        ThemeColors.TextStyle style = ThemeColors.current().table();
        int color = style.argb(fadeAlpha);
        float scale = layout.textScale();
        int left = layout.tableTextLeft();
        int right = layout.tableTextRight();

        for (int row = 0; row < SummaryLayout.TABLE_ROWS; row++) {
            int y = layout.tableRowY(row);
            String value = NumberFormatter.formatLargeNumber(shown[row]);
            int valueWidth = RenderUtils.scaledWidth(font, value, scale);
            int reserved = Math.max(valueWidth,
                    RenderUtils.scaledWidth(font, NumberFormatter.formatLargeNumber(values[row]), scale));
            int labelBudget = right - left - reserved - layout.s(SummaryLayout.TABLE_MIN_GAP);
            String label = RenderUtils.truncateWithEllipsis(font,
                    Component.translatable(TABLE_KEYS[row]).getString(),
                    Math.max(1, Math.round(labelBudget / scale)));

            RenderUtils.renderScaledText(context, font, label, left, y, color, scale, style.shadow());
            RenderUtils.renderScaledText(context, font, value, right - valueWidth, y, color, scale, style.shadow());
            if (layout.book()) {
                renderLeader(context, layout, left + RenderUtils.scaledWidth(font, label, scale), right - reserved, y,
                        style.argb(fadeAlpha * LEADER_ALPHA));
            }
        }
    }

    private static void renderLeader(GuiGraphics context, SummaryLayout layout, int from, int to,
                                     int rowY, int color) {
        int dot = layout.s(1);
        int y = rowY + layout.s(SummaryLayout.LEADER_ROW);
        for (int x : leaderDots(from, to, layout.scale)) {
            RenderHelper.fillQuad(context, x, y, x + dot, y + dot, color, color, color, color);
        }
        context.flush();
    }

    static int[] leaderDots(int from, int to, int scale) {
        int step = SummaryLayout.LEADER_STEP * scale;
        int first = from + (SummaryLayout.LEADER_GAP - 1) * scale;
        int end = to - SummaryLayout.LEADER_GAP * scale - scale;
        if (first > end) return new int[0];
        int[] dots = new int[(end - first) / step + 1];
        for (int i = 0; i < dots.length; i++) dots[i] = first + i * step;
        return dots;
    }

    static long countDuration(int value) {
        long decades = Math.round(COUNT_PER_DECADE_MS * Math.log10(Math.max(1, Math.abs((long) value))));
        return Math.min(COUNT_MAX_MS, COUNT_BASE_MS + decades);
    }

    static int[] counted(int[] values, long elapsed) {
        int[] shown = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            double progress = Math.min(1.0, Math.max(0L, elapsed) / (double) countDuration(values[i]));
            double eased = progress * (2.0 - progress);
            shown[i] = progress >= 1.0 ? values[i] : (int) Math.round(values[i] * eased);
        }
        return shown;
    }

    private static int[] values(DailySummaryPacket.PlayerDailySummary player) {
        return new int[]{
                player.blocksDestroyed(),
                player.distanceWalked() / 100,
                player.mobsKilled(),
                player.deaths(),
                player.jumps(),
                player.damageDealt() / 10
        };
    }
}
