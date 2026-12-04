package mt.client.ui.summary;

import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

public final class FrameRenderer {

    private FrameRenderer() {}

    public static void render(GuiGraphics context, SummaryLayout layout, float fadeAlpha) {
        RenderHelper.blitTexture(context, SummaryConstants.getFrameTexture(),
                layout.frameX, layout.frameY, layout.frameWidth(), layout.frameHeight(), fadeAlpha);

        RenderHelper.blitTexture(context, SummaryConstants.getInfoTexture(),
                layout.infoX(), layout.infoY(),
                layout.s(SummaryConstants.INFO_TEXTURE_WIDTH),
                layout.s(SummaryConstants.INFO_TEXTURE_HEIGHT), fadeAlpha);
    }

    public static void renderBadge(GuiGraphics context, Font font, SummaryLayout layout,
                                   Component headline, float fadeAlpha) {
        float textScale = layout.textScale();
        int inset = layout.s(SummaryConstants.BADGE_BORDER + SummaryConstants.BADGE_INSET);
        int area = layout.badgeAreaWidth();

        List<String> lines = fit(font, headline.getString(), badgeTextWidth(layout), layout.badgeLines());
        int textWidth = 0;
        for (String line : lines) textWidth = Math.max(textWidth, RenderUtils.scaledWidth(font, line, textScale));

        int width = Math.min(area, textWidth + inset * 2);
        int height = layout.badgeHeight(lines.size());
        int x = RenderUtils.centeredX(layout.badgeAreaX(), area, width);
        int y = layout.badgeAreaY() + (layout.badgeAreaHeight() - height) / 2;

        if (layout.book()) {
            int underline = Math.min(area, textWidth + layout.s(SummaryConstants.UNDERLINE_OVERHANG * 2));
            int underlineHeight = layout.s(SummaryConstants.UNDERLINE_TEXTURE_HEIGHT);
            RenderHelper.blitThreeSlice(context, SummaryConstants.getUnderlineTexture(),
                    RenderUtils.centeredX(layout.badgeAreaX(), area, underline), layout.underlineY(),
                    underline, underlineHeight, SummaryConstants.UNDERLINE_TEXTURE_WIDTH,
                    SummaryConstants.UNDERLINE_TEXTURE_HEIGHT, SummaryConstants.UNDERLINE_CAP, layout.scale, fadeAlpha);
        } else {
            RenderHelper.blitNineSlice(context, SummaryConstants.getBadgeTexture(), x, y, width, height,
                    SummaryConstants.BADGE_TEXTURE_WIDTH, SummaryConstants.BADGE_TEXTURE_HEIGHT,
                    SummaryConstants.BADGE_BORDER, layout.scale, fadeAlpha);
        }

        ThemeColors.TextStyle style = ThemeColors.current().badge();
        int band = layout.s(SummaryConstants.BADGE_TEXTURE_HEIGHT);
        int bookTop = layout.badgeAreaY() + layout.s((layout.badgeLines() - lines.size()) * SummaryLayout.BADGE_LINE_STEP);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int step = layout.s(i * SummaryLayout.BADGE_LINE_STEP);
            int lineY = layout.book() ? bookTop + step
                    : RenderUtils.centeredTextY(y + step, band, textScale, style.shadow());
            RenderUtils.renderScaledText(context, font, line,
                    RenderUtils.centeredX(x, width, RenderUtils.scaledWidth(font, line, textScale)),
                    lineY, style.argb(fadeAlpha), textScale, style.shadow());
        }
    }

    public static int badgeTextWidth(SummaryLayout layout) {
        int inset = layout.s(SummaryConstants.BADGE_BORDER + SummaryConstants.BADGE_INSET);
        return Math.max(1, Math.round((layout.badgeAreaWidth() - inset * 2) / layout.textScale()));
    }

    private static List<String> fit(Font font, String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>(maxLines);
        String rest = text;
        while (lines.size() < maxLines - 1) {
            List<FormattedText> parts = font.getSplitter().splitLines(rest, width, Style.EMPTY);
            if (parts.size() <= 1) break;
            String first = parts.get(0).getString();
            lines.add(first);
            rest = rest.substring(first.length()).stripLeading();
        }
        lines.add(RenderUtils.truncateWithEllipsis(font, rest, width));
        return lines;
    }
}
