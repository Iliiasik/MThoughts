package mt.client.ui.config;

import mt.client.render.NightmareField;
import mt.client.render.OverlayRect;
import mt.client.render.SleepOverlayRenderer;
import mt.client.render.SpaceField;
import mt.client.render.StarField;
import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.List;

import static mt.client.render.SleepOverlayRenderer.BASE_H;
import static mt.client.render.SleepOverlayRenderer.BASE_W;
import static mt.client.render.SleepOverlayRenderer.FULL_MOON_TEXTURE;
import static mt.client.render.SleepOverlayRenderer.GROUP_TOP_PERCENT;
import static mt.client.render.SleepOverlayRenderer.NIGHTMARE_PROGRESS_TEXTURE;
import static mt.client.render.SleepOverlayRenderer.PROGRESS_TEXTURE;
import static mt.client.render.SleepOverlayRenderer.PROGRESS_TEXTURE_HEIGHT;
import static mt.client.render.SleepOverlayRenderer.PROGRESS_TEXTURE_WIDTH;
import static mt.client.render.SleepOverlayRenderer.PROGRESS_TRACK_ALPHA;
import static mt.client.render.SleepOverlayRenderer.SKULL_TEXTURE;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_GAP;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_IMAGE_SIZE;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_LINE_SPACING;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_PROGRESS_GAP;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_PROGRESS_HEIGHT;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_PROGRESS_WIDTH;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_TEXT_DRIFT;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_TEXT_SCALE;
import static mt.client.render.SleepOverlayRenderer.VIRTUAL_TEXT_WIDTH;

final class OverlayPreview {
    static final int MIN_SCREEN_WIDTH = 640;

    private static final String KEY = "screen.midnightthoughts.config.preview.";
    private static final float PROGRESS_RATIO = PROGRESS_TEXTURE_HEIGHT / (float) PROGRESS_TEXTURE_WIDTH;
    private static final long STALL_MS = 60000;
    private static final int SLIDES = 2;
    private static final int WORLD = 0x1B2A3A;
    private static final float BORDER_ALPHA = 0.25f;
    private static final int SLEEP_DIM = 0x101020;
    private static final float SLEEP_DIM_ALPHA = 220f / 255f;
    private static final long SHOW_PAUSE_MS = 500;

    private final StarField stars = new StarField();
    private final SpaceField space = new SpaceField();
    private final NightmareField nightmares = new NightmareField();
    private final boolean nightmare;
    private long phaseStart = Util.getMillis();
    private long showStart = -1;
    private boolean lyingDown;
    private long phaseLength = 1;
    private Phase phase = Phase.IN;
    private int slide;
    private final String[] samples = new String[SLIDES];
    private String wrappedText;
    private int wrappedWidth;
    private List<String> wrapped = List.of();

    OverlayPreview(boolean nightmare) {
        this.nightmare = nightmare;
    }

    void restart() {
        long now = Util.getMillis();
        showStart = -1;
        lyingDown = false;
        phaseStart = now;
        phaseLength = 1;
        phase = Phase.OUT;
        stars.reset(now);
        space.reset(now);
        nightmares.reset(now);
    }

    void show() {
        showStart = Util.getMillis();
        lyingDown = false;
    }

    private long lieDownAt(MidnightThoughtsConfig.SleepOverlaySettings o) {
        return showStart + Math.max(1, o.overlayFadeOutMs) + SHOW_PAUSE_MS;
    }

    private float shown(MidnightThoughtsConfig.SleepOverlaySettings o, long now) {
        if (showStart < 0) return 1f;
        long elapsed = now - showStart;
        int out = Math.max(1, o.overlayFadeOutMs);
        if (elapsed < out) return 1f - RenderUtils.easeInOut(elapsed / (float) out);
        long asleep = now - lieDownAt(o);
        if (asleep < 0) return 0f;
        int in = Math.max(1, o.overlayFadeInMs);
        return asleep < in ? RenderUtils.easeInOut(asleep / (float) in) : 1f;
    }

    void tick(long now) {
        stars.tick(now);
    }

    void paint(GuiGraphics graphics, MidnightThoughtsConfig.SleepOverlaySettings o, int x, int y, int w, int h,
               float alpha) {
        Font font = Minecraft.getInstance().font;
        Timeline time = timeline(o, Util.getMillis());
        Matrix4f pose = graphics.pose().last().pose();
        int shiftX = Math.round(pose.m30());
        int shiftY = Math.round(pose.m31());
        graphics.enableScissor(x + shiftX, y + shiftY, x + w + shiftX, y + h + shiftY);
        graphics.fill(x, y, x + w, y + h, ConfigStyle.argb(WORLD, alpha));
        graphics.fill(x, y, x + w, y + h, ConfigStyle.argb(SLEEP_DIM, SLEEP_DIM_ALPHA * alpha));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);

        float presence = time.overlay * alpha;
        SleepOverlayRenderer.drawBackdrop(graphics, w, h, o.overlayOpacity * presence, nightmare);

        float base = Math.min(w / BASE_W, h / BASE_H);
        float imageScale = base * o.imageScale;
        float textScale = base * o.textScale;
        int imageSize = Math.max(1, Math.round(VIRTUAL_IMAGE_SIZE * imageScale));
        int gap = Math.round(VIRTUAL_GAP * imageScale);
        int centerX = w / 2;
        float progressScale = o.enableImage ? imageScale : base;
        int progressHeight = Math.max(1, Math.round(VIRTUAL_PROGRESS_HEIGHT * progressScale));
        int aboveText = o.enableImage
                ? imageSize + gap
                : o.showSlideProgress ? progressHeight + Math.round(VIRTUAL_PROGRESS_GAP * base) : 0;
        int imageTop = o.enableImage
                ? Math.round(h * GROUP_TOP_PERCENT)
                : SleepOverlayRenderer.centeredTop(h, RenderUtils.pixelScale(VIRTUAL_TEXT_SCALE * textScale), aboveText,
                        o.showSlideProgress ? (progressHeight - barHeight(base)) / 2.0f : 0.0f,
                        font.lineHeight + VIRTUAL_LINE_SPACING, font.lineHeight);
        int textTop = imageTop + aboveText;
        int textWidth = Math.round(VIRTUAL_TEXT_WIDTH * textScale);
        int progressTop = o.enableImage
                ? imageTop + imageSize + Math.max(0, (gap - progressHeight) / 2)
                : imageTop;
        List<OverlayRect> zones = SleepOverlayRenderer.contentZones(centerX, imageTop, imageSize, o.enableImage, textTop,
                textWidth, font.lineHeight + VIRTUAL_LINE_SPACING, textScale, base,
                o.showSlideProgress ? progressTop : -1, progressHeight, progressScale);

        if (nightmare) {
            if (o.enableStarDust) nightmares.render(graphics, w, h, presence);
        } else {
            if (o.enableSpaceObjects) {
                space.layout(w, h, base, zones);
                space.render(graphics, presence);
            }
            if (o.enableStarDust) {
                stars.render(graphics, w, h, zones, base, o.enableSpaceObjects ? space : null, presence);
            }
        }
        if (o.enableImage) {
            RenderHelper.blitTexture(graphics, nightmare ? SKULL_TEXTURE : FULL_MOON_TEXTURE, centerX - imageSize / 2, imageTop,
                    imageSize, imageSize, o.imageOpacity * presence);
        }
        float textAlpha = time.text * presence;
        float drift = VIRTUAL_TEXT_DRIFT * base * (time.leaving ? -(1f - time.text) : 1f - time.text);
        drawText(graphics, font, sample(time.slide), centerX + drift, textTop, textWidth, textScale,
                o.textOpacity * textAlpha);
        if (o.showSlideProgress) {
            drawProgress(graphics, centerX, progressTop, progressHeight, progressScale, time.progress, textAlpha, presence);
        }
        graphics.pose().popPose();
        graphics.flush();
        graphics.disableScissor();
        int border = ConfigStyle.argb(ConfigStyle.TEXT, alpha * BORDER_ALPHA);
        graphics.fill(x, y, x + w, y + 1, border);
        graphics.fill(x, y + h - 1, x + w, y + h, border);
        graphics.fill(x, y + 1, x + 1, y + h - 1, border);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    private String sample(int slide) {
        if (samples[slide] == null) {
            samples[slide] = Component.translatable(KEY + (nightmare ? "nightmare." : "sample.") + (slide + 1)).getString();
        }
        return samples[slide];
    }

    private void drawText(GuiGraphics graphics, Font font, String text, float centerX, int top, int width,
                          float textScale, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < 4) return;
        float gui = RenderUtils.guiScale();
        float scale = RenderUtils.pixelScale(VIRTUAL_TEXT_SCALE * textScale);
        List<String> lines = wrap(font, text, Math.max(1, Math.round(width / scale)));
        int lineHeight = font.lineHeight + VIRTUAL_LINE_SPACING;
        Matrix4f pose = graphics.pose().last().pose();
        float snappedX = Math.round((pose.m30() + centerX) * gui) / gui - pose.m30();
        float snappedY = Math.round((pose.m31() + top) * gui) / gui - pose.m31();
        graphics.pose().pushPose();
        graphics.pose().translate(snappedX, snappedY, 0);
        graphics.pose().scale(scale, scale, 1.0f);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            graphics.drawString(font, line, -font.width(line) / 2, i * lineHeight, (a << 24) | 0xFFFFFF, true);
        }
        graphics.pose().popPose();
    }

    private List<String> wrap(Font font, String text, int width) {
        if (!text.equals(wrappedText) || width != wrappedWidth) {
            wrapped = SleepOverlayRenderer.wrapText(text, font, width);
            wrappedText = text;
            wrappedWidth = width;
        }
        return wrapped;
    }

    private void drawProgress(GuiGraphics graphics, int centerX, int y, int height, float scale, float fraction,
                              float fill, float presence) {
        int barWidth = Math.max(4, Math.round(VIRTUAL_PROGRESS_WIDTH * scale));
        int barHeight = barHeight(scale);
        int x = centerX - barWidth / 2;
        int top = y + (height - barHeight) / 2;
        ResourceLocation texture = nightmare ? NIGHTMARE_PROGRESS_TEXTURE : PROGRESS_TEXTURE;
        RenderHelper.blitTexture(graphics, texture, x, top, barWidth, barHeight, PROGRESS_TRACK_ALPHA * presence);
        RenderHelper.blitTextureLeft(graphics, texture, x, top, barWidth, barHeight, barWidth * (1f - fraction), fill);
    }

    private static int barHeight(float scale) {
        return Math.max(1, Math.round(Math.max(4, Math.round(VIRTUAL_PROGRESS_WIDTH * scale)) * PROGRESS_RATIO));
    }

    private Timeline timeline(MidnightThoughtsConfig.SleepOverlaySettings o, long now) {
        if (now - phaseStart > STALL_MS) {
            phaseStart = now;
            phase = Phase.IN;
            phaseLength = Math.max(1, o.fadeInDurationMs);
        }
        boolean waking = showStart >= 0 && now < lieDownAt(o);
        if (showStart >= 0 && !waking && !lyingDown) {
            lyingDown = true;
            slide = (slide + 1) % SLIDES;
            phase = Phase.HOLD;
            phaseStart = lieDownAt(o);
            phaseLength = holdLength(o);
        }
        while (now - phaseStart >= phaseLength) {
            if (waking && phase == Phase.HOLD) break;
            phaseStart += phaseLength;
            switch (phase) {
                case IN -> {
                    phase = Phase.HOLD;
                    phaseLength = holdLength(o);
                }
                case HOLD -> {
                    phase = Phase.OUT;
                    phaseLength = Math.max(1, o.fadeOutDurationMs);
                }
                case OUT -> {
                    phase = Phase.IN;
                    phaseLength = Math.max(1, o.fadeInDurationMs);
                    slide = (slide + 1) % SLIDES;
                }
            }
        }
        float overlay = shown(o, now);
        float local = Math.min(1f, (now - phaseStart) / (float) phaseLength);
        return switch (phase) {
            case IN -> new Timeline(overlay, slide, RenderUtils.easeInOut(local), 0, false);
            case HOLD -> new Timeline(overlay, slide, 1, local, false);
            case OUT -> new Timeline(overlay, slide, 1 - RenderUtils.easeInOut(local), 1, true);
        };
    }

    private static long holdLength(MidnightThoughtsConfig.SleepOverlaySettings o) {
        int spread = Math.max(0, o.maxSlideDisplayTimeMs - o.minSlideDisplayTimeMs);
        return Math.max(1, o.minSlideDisplayTimeMs + spread / 2);
    }

    private enum Phase { IN, HOLD, OUT }

    private record Timeline(float overlay, int slide, float text, float progress, boolean leaving) {}
}
