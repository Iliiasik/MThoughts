package mt.client.ui.engine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

public class RenderUtils {

    public static final int MIN_FONT_ALPHA = 4;
    private static final float GLYPH_HEIGHT = 8.0f;
    private static final float SHADOWED_INK_HEIGHT = 9.0f;

    public static int alphaByte(float alpha) {
        if (Float.isNaN(alpha)) return 0;
        return Mth.clamp(Math.round(alpha * 255f), 0, 255);
    }

    public static float guiScale() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    public static float pixelScale(float scale) {
        float gui = guiScale();
        return Math.max(1, Math.round(scale * gui)) / gui;
    }

    public static float smoothstep(float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        return clamped * clamped * (3.0f - 2.0f * clamped);
    }

    public static float easeInOut(float t) {
        float clamped = Mth.clamp(t, 0.0f, 1.0f);
        return clamped < 0.5f ? 2 * clamped * clamped : 1 - (float) Math.pow(-2 * clamped + 2, 2) / 2;
    }

    public static int mix(int from, int to, float amount) {
        int r = channel(from >> 16, to >> 16, amount);
        int g = channel(from >> 8, to >> 8, amount);
        int b = channel(from, to, amount);
        return r << 16 | g << 8 | b;
    }

    private static int channel(int from, int to, float amount) {
        int a = from & 0xFF;
        return Math.round(a + ((to & 0xFF) - a) * amount);
    }

    public static int scaledWidth(Font font, String text, float scale) {
        return Math.round(font.width(text) * scale);
    }

    public static int centeredX(int boxX, int boxWidth, int contentWidth) {
        return boxX + Math.round((boxWidth - contentWidth) / 2.0f);
    }

    public static int centeredTextY(int boxY, int boxHeight, float scale, boolean shadow) {
        float ink = (shadow ? SHADOWED_INK_HEIGHT : GLYPH_HEIGHT) * scale;
        return boxY + Math.round((boxHeight - ink) / 2.0f);
    }

    public static void renderScaledText(GuiGraphics context, Font font, String text,
                                        int x, int y, int color, float scale, boolean shadow) {
        context.pose().pushPose();
        context.pose().translate(x, y, 0);
        context.pose().scale(scale, scale, 1.0f);
        context.drawString(font, text, 0, 0, color, shadow);
        context.pose().popPose();
    }

    public static String truncateWithEllipsis(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty()) return text;
        if (font.width(text) <= maxWidth) return text;

        String ellipsis = "...";
        int budget = maxWidth - font.width(ellipsis);
        if (budget <= 0) return ellipsis;

        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (font.width(text.substring(0, mid)) <= budget) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo) + ellipsis;
    }
}
