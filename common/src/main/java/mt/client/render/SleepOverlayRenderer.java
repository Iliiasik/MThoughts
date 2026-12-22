package mt.client.render;

import mt.MTConstants;
import mt.client.manager.SleepStateManager;
import mt.client.manager.WellRestedClientState;
import mt.client.model.Slide;
import mt.client.model.SlideCategory;
import mt.client.service.SlideService;
import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import mt.config.MidnightThoughtsConfig;
import mt.integration.mca.McaCompat;
import mt.network.packet.RequestMoonPhasePacket;
import mt.platform.MTClientNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class SleepOverlayRenderer {
    public static final ResourceLocation SKULL_TEXTURE = MTConstants.id("textures/gui/shared/overlay/nightmares/skull.png");
    public static final ResourceLocation PROGRESS_TEXTURE = MTConstants.id("textures/gui/shared/overlay/space/progress.png");
    public static final ResourceLocation NIGHTMARE_PROGRESS_TEXTURE = MTConstants.id("textures/gui/shared/overlay/nightmares/progress.png");

    public static final ResourceLocation FULL_MOON_TEXTURE = MTConstants.id("textures/gui/shared/overlay/moon_phases/full_moon.png");

    private static final ResourceLocation[] MOON_PHASE_TEXTURES = {
            FULL_MOON_TEXTURE,
            MTConstants.id("textures/gui/shared/overlay/moon_phases/waning_gibbous.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/last_quarter.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/waning_crescent.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/new_moon.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/waxing_crescent.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/first_quarter.png"),
            MTConstants.id("textures/gui/shared/overlay/moon_phases/waxing_gibbous.png")
    };

    public static final float BASE_W = 1920.0f;
    public static final float BASE_H = 1080.0f;
    public static final int VIRTUAL_IMAGE_SIZE = 252;
    public static final int VIRTUAL_GAP = 56;
    public static final int VIRTUAL_TEXT_WIDTH = 1040;
    private static final int VIRTUAL_TEXT_BLOCK = 200;
    public static final float VIRTUAL_TEXT_SCALE = 3.4f;
    public static final int VIRTUAL_LINE_SPACING = 6;
    public static final int VIRTUAL_PROGRESS_WIDTH = 220;
    public static final int VIRTUAL_PROGRESS_HEIGHT = 15;
    public static final int VIRTUAL_PROGRESS_GAP = 20;
    public static final int PROGRESS_TEXTURE_WIDTH = 44;
    public static final int PROGRESS_TEXTURE_HEIGHT = 3;
    private static final int MOON_TEXTURE_SIZE = 18;
    private static final int SKULL_TEXTURE_SIZE = 20;
    public static final int VIRTUAL_TEXT_DRIFT = 12;
    public static final float PROGRESS_TRACK_ALPHA = 0.18f;
    public static final float GROUP_TOP_PERCENT = 0.30f;
    private static final int MAX_TEXT_LINES = 6;
    private static final int CENTERED_LINES = 2;
    private static final int SHORT_TEXT_LINES = 2;
    private static final int LEAVE_BED_OFFSET = 40;
    private static final int LEAVE_BED_MARGIN = 4;

    private final SleepStateManager sleepStateManager;
    private final SlideService slideService;
    private final MidnightThoughtsConfig config;
    private final StarField starField = new StarField();
    private final SpaceField spaceField = new SpaceField();
    private final NightmareField nightmareField = new NightmareField();

    private final SleepPresence presence = new SleepPresence();
    private final SlideSequencer slides;
    private float overlayAlpha = 0f;
    private boolean texturesWarm = false;
    private int moonPhase = 0;
    private boolean isNightmareOverlay = false;

    private final LayoutCache currentCache = new LayoutCache();
    private final LayoutCache outgoingCache = new LayoutCache();

    private record TextLayout(List<String> lines, float scale) {}

    private static final class LayoutCache {
        private Slide slide;
        private int width = -1;
        private float scale = Float.NaN;
        private TextLayout layout;

        TextLayout get(Slide source, Font font, int textAreaWidth, float uiScale) {
            if (source != slide || textAreaWidth != width || uiScale != scale) {
                slide = source;
                width = textAreaWidth;
                scale = uiScale;
                layout = layoutText(source.text(), font, textAreaWidth, uiScale);
            }
            return layout;
        }
    }

    public SleepOverlayRenderer(SleepStateManager sleepStateManager, SlideService slideService, MidnightThoughtsConfig config) {
        this.sleepStateManager = sleepStateManager;
        this.slideService = slideService;
        this.config = config;
        this.slides = new SlideSequencer(new SlideSequencer.Source() {
            @Override
            public Slide next() {
                return getNightmareAwareSlide();
            }

            @Override
            public int durationMs(Slide slide) {
                return config.getSlideDisplayTime(slideService.relativeLength(slide));
            }

            @Override
            public int fadeOutMs() {
                return config.getFadeOutDurationMs();
            }

            @Override
            public int fadeInMs() {
                return config.getFadeInDurationMs();
            }
        });
    }

    public void setMoonPhase(int moonPhase) {
        this.moonPhase = moonPhase;
    }

    public void tick() {
        if (!config.isEnableOverlay()) {
            switchOff();
            return;
        }
        slideService.prepare();
        warmTextures();

        long now = Util.getMillis();
        SleepStateManager.Phase phase = sleepStateManager.phase();
        fadePresence(now);
        SleepPresence.Change change = presence.track(now, phase);
        if (change == SleepPresence.Change.STARTED) onSleepStart(now);
        else if (change == SleepPresence.Change.ENDED) onSleepEnd();

        if (phase.sleeping() && presence.visible()) {
            syncNightmareState(now);
            if (config.isEnableStarDust() && !isNightmareOverlay) {
                starField.tick(now);
            }
        }
    }

    private void switchOff() {
        if (presence.visible()) onSleepEnd();
        presence.reset();
        slideService.release();
    }

    private void warmTextures() {
        if (texturesWarm) return;
        TextureManager textures = Minecraft.getInstance().getTextureManager();
        textures.getTexture(SKULL_TEXTURE);
        textures.getTexture(PROGRESS_TEXTURE);
        textures.getTexture(NIGHTMARE_PROGRESS_TEXTURE);
        for (ResourceLocation moon : MOON_PHASE_TEXTURES) textures.getTexture(moon);
        if (config.isEnableSpaceObjects()) SpaceField.warmTextures(textures);
        texturesWarm = true;
    }

    private void fadePresence(long now) {
        presence.fade(now, sleepStateManager.phase(), config.getOverlayFadeInMs(), config.getOverlayFadeOutMs());
    }

    private void syncNightmareState(long now) {
        boolean nightmare = WellRestedClientState.isNightmareMode();
        if (nightmare == isNightmareOverlay) return;

        isNightmareOverlay = nightmare;
        startSlides(now);
    }

    private void startSlides(long now) {
        slides.start(now);
        if (isNightmareOverlay) {
            nightmareField.reset(now);
        } else {
            starField.reset(now);
            spaceField.reset(now);
        }
    }

    private void onSleepStart(long now) {
        MTClientNetwork.sendToServer(new RequestMoonPhasePacket());
        if (config.isEnableDailySummaryScreen()) prewarmSummaryHeads();
        isNightmareOverlay = WellRestedClientState.isNightmareMode();
        startSlides(now);
    }

    private void onSleepEnd() {
        slides.stop();
        isNightmareOverlay = false;
    }

    private static void prewarmSummaryHeads() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            McaCompat.prewarm(info.getProfile().getId());
        }
    }

    private Slide getNightmareAwareSlide() {
        if (WellRestedClientState.isNightmareMode()) {
            Slide s = slideService.next(slideService.currentLanguage(), SlideCategory.NIGHTMARE);
            if (s != null) return s;
        }
        return slideService.next();
    }

    public void render(GuiGraphics context, int screenWidth, int screenHeight) {
        if (!config.isEnableOverlay()) return;
        long now = Util.getMillis();
        fadePresence(now);
        if (!presence.showing()) return;
        overlayAlpha = RenderUtils.easeInOut(presence.presence());
        drawBackdrop(context, screenWidth, screenHeight, config.getOverlayOpacity() * overlayAlpha, isNightmareOverlay);
        slides.hold(!sleepStateManager.phase().sleeping());
        slides.update(now);
        renderContent(context, screenWidth, screenHeight, now);
        context.flush();
    }

    public static void drawBackdrop(GuiGraphics context, int w, int h, float strength, boolean nightmare) {
        int rgb = nightmare ? 0x1A0000 : 0x000000;
        int baseA = RenderUtils.alphaByte(strength * 0.6f);
        int edgeA = RenderUtils.alphaByte(strength);
        int bandH = Math.round(h * 0.42f);
        int bandW = Math.round(w * 0.30f);
        drawVignette(context, w, h, (baseA << 24) | rgb, bandH, bandW, (edgeA << 24) | rgb, rgb);
    }

    public static void drawVignette(GuiGraphics context, int w, int h, int wash, int bandH, int bandW, int edge, int clear) {
        RenderHelper.fillQuad(context, 0, 0, w, h, wash, wash, wash, wash);
        RenderHelper.fillQuad(context, 0, 0, w, bandH, edge, clear, clear, edge);
        RenderHelper.fillQuad(context, 0, h - bandH, w, h, clear, edge, edge, clear);
        RenderHelper.fillQuad(context, 0, 0, bandW, h, edge, edge, clear, clear);
        RenderHelper.fillQuad(context, w - bandW, 0, w, h, clear, clear, edge, edge);
        context.flush();
    }

    private void renderContent(GuiGraphics context, int w, int h, long now) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        float baseScale = Math.min(w / BASE_W, h / BASE_H);
        float imageScale = baseScale * config.getOverlayImageScale();
        float textScale = baseScale * config.getOverlayTextScale();
        int imageSize = Math.max(1, Math.round(VIRTUAL_IMAGE_SIZE * imageScale));
        int gap = Math.round(VIRTUAL_GAP * imageScale);
        int textAreaWidth = Math.round(VIRTUAL_TEXT_WIDTH * textScale);
        int lineHeight = font.lineHeight + VIRTUAL_LINE_SPACING;
        int centerX = w / 2;
        boolean showImage = config.isEnableImage();

        float imageBlockShift = showImage
                ? (VIRTUAL_IMAGE_SIZE + VIRTUAL_GAP) * (1.0f - config.getOverlayImageScale())
                : 0.0f;
        float textBlockShift = VIRTUAL_TEXT_BLOCK * (1.0f - config.getOverlayTextScale());
        int groupShift = Math.round((imageBlockShift + textBlockShift) * baseScale / 2.0f);
        boolean showProgress = config.isShowSlideProgress();
        float progressScale = showImage ? imageScale : baseScale;
        int progressHeight = Math.max(1, Math.round(VIRTUAL_PROGRESS_HEIGHT * progressScale));
        int aboveText = showImage
                ? imageSize + gap
                : showProgress ? progressHeight + Math.round(VIRTUAL_PROGRESS_GAP * baseScale) : 0;
        int imageTop;
        if (showImage) {
            imageTop = Math.round(h * GROUP_TOP_PERCENT) + groupShift;
        } else {
            float barHeight = PROGRESS_TEXTURE_HEIGHT * progressTexel(progressScale) / RenderUtils.guiScale();
            imageTop = centeredTop(h, RenderUtils.pixelScale(VIRTUAL_TEXT_SCALE * textScale), aboveText,
                    showProgress ? (progressHeight - barHeight) / 2.0f : 0.0f, lineHeight, font.lineHeight);
        }
        float fullTextScale = RenderUtils.pixelScale(VIRTUAL_TEXT_SCALE * textScale);
        int fullText = Math.round(((MAX_TEXT_LINES - 1) * lineHeight + font.lineHeight) * fullTextScale);
        imageTop -= liftAboveLeaveBed(h, imageTop, imageTop + aboveText + fullText);
        int progressTop = showImage
                ? imageTop + imageSize + Math.max(0, (gap - progressHeight) / 2)
                : imageTop;
        int textTop = imageTop + aboveText;
        List<OverlayRect> contentZones = contentZones(centerX, imageTop, imageSize, showImage,
                textTop, textAreaWidth, lineHeight, textScale, baseScale,
                showProgress ? progressTop : -1, progressHeight, progressScale);

        if (isNightmareOverlay) {
            if (config.isEnableNightmareGlow()) {
                nightmareField.render(context, w, h, overlayAlpha);
            }
        } else {
            boolean space = config.isEnableSpaceObjects();
            if (space) {
                spaceField.layout(w, h, baseScale, contentZones);
                spaceField.render(context, overlayAlpha);
            }
            if (config.isEnableStarDust()) {
                starField.render(context, w, h, contentZones, baseScale, space ? spaceField : null, overlayAlpha);
            }
        }

        if (showImage) {
            renderImage(context, centerX, imageTop, imageSize);
        }

        float outgoingAlpha = slides.outgoingAlpha();
        if (slides.outgoing() != null && outgoingAlpha > 0.01f) {
            TextLayout outgoing = outgoingCache.get(slides.outgoing(), font, textAreaWidth, textScale);
            float drift = VIRTUAL_TEXT_DRIFT * baseScale * (1f - outgoingAlpha);
            drawLayout(context, font, outgoing, centerX - drift, textTop, lineHeight, outgoingAlpha * overlayAlpha);
        }

        float incomingAlpha = slides.incomingAlpha();
        if (slides.current() != null && incomingAlpha > 0.01f) {
            TextLayout currentLayout = currentCache.get(slides.current(), font, textAreaWidth, textScale);
            float drift = VIRTUAL_TEXT_DRIFT * baseScale * (1f - incomingAlpha);
            drawLayout(context, font, currentLayout, centerX + drift, textTop, lineHeight, incomingAlpha * overlayAlpha);
        }

        if (showProgress && slides.active()) {
            drawProgress(context, centerX, progressTop, progressHeight, progressScale, slides.progress(now), incomingAlpha * overlayAlpha);
        }
    }

    public static int centeredTop(int h, float textPixelScale, int aboveText, float topInset, int lineHeight, int glyphHeight) {
        float text = ((CENTERED_LINES - 1) * lineHeight + glyphHeight) * textPixelScale;
        return Math.round((h - topInset - aboveText - text) / 2.0f);
    }

    public static int liftAboveLeaveBed(int h, int top, int textBottom) {
        int overlap = textBottom - (h - LEAVE_BED_OFFSET - LEAVE_BED_MARGIN);
        return Math.clamp(overlap, 0, Math.max(0, top));
    }

    public static List<OverlayRect> contentZones(int centerX, int imageTop, int imageSize, boolean showImage,
            int textTop, int textAreaWidth, int lineHeight,
            float textScale, float baseScale,
            int progressTop, int progressHeight, float progressScale) {
        List<OverlayRect> zones = new ArrayList<>(3);
        if (showImage) {
            zones.add(new OverlayRect(centerX - imageSize / 2, imageTop,
                    centerX + imageSize / 2, imageTop + imageSize));
        }
        if (progressTop >= 0) {
            int halfProgress = Math.round(VIRTUAL_PROGRESS_WIDTH * progressScale) / 2;
            zones.add(new OverlayRect(centerX - halfProgress, progressTop,
                    centerX + halfProgress, progressTop + progressHeight));
        }
        float drawnTextScale = RenderUtils.pixelScale(VIRTUAL_TEXT_SCALE * textScale);
        int textBlockHeight = Math.round(MAX_TEXT_LINES * lineHeight * drawnTextScale);
        int bottom = textTop + textBlockHeight + Math.round(18 * baseScale);
        zones.add(new OverlayRect(centerX - textAreaWidth / 2, textTop, centerX + textAreaWidth / 2, bottom));
        return zones;
    }

    private void renderImage(GuiGraphics context, int centerX, int top, int size) {
        ResourceLocation texture = isNightmareOverlay
                ? SKULL_TEXTURE
                : MOON_PHASE_TEXTURES[Math.floorMod(moonPhase, MOON_PHASE_TEXTURES.length)];
        int textureSize = isNightmareOverlay ? SKULL_TEXTURE_SIZE : MOON_TEXTURE_SIZE;

        float guiScale = RenderUtils.guiScale();
        int pixelSize = textureSize * snappedTexel(size * guiScale / textureSize);
        int x = centeredPixel(centerX, guiScale, pixelSize);
        int y = centeredPixel(top + size / 2f, guiScale, pixelSize);

        enterScreenPixels(context, guiScale);
        RenderHelper.blitTexture(context, texture, x, y, pixelSize, pixelSize, config.getImageOpacity() * overlayAlpha);
        context.pose().popPose();
    }

    private static int centeredPixel(float center, float guiScale, int size) {
        return Math.round(center * guiScale) - size / 2;
    }

    private static void enterScreenPixels(GuiGraphics context, float guiScale) {
        context.pose().pushPose();
        context.pose().scale(1.0f / guiScale, 1.0f / guiScale, 1.0f);
    }

    private static int snappedTexel(float pixelsPerTexel) {
        return Math.max(1, Math.round(pixelsPerTexel));
    }

    private static int progressTexel(float uiScale) {
        return snappedTexel(VIRTUAL_PROGRESS_WIDTH * uiScale * RenderUtils.guiScale() / PROGRESS_TEXTURE_WIDTH);
    }

    private static TextLayout layoutText(String text, Font font, int textAreaWidth, float uiScale) {
        float base = VIRTUAL_TEXT_SCALE * uiScale;
        float minScale = base * 0.60f;
        float maxScale = base * 1.25f;
        float scale = base;
        List<String> lines = wrapText(text, font, Math.max(1, Math.round(textAreaWidth / scale)));

        int guard = 0;
        while (lines.size() > MAX_TEXT_LINES && scale > minScale && guard++ < 20) {
            scale = Math.max(minScale, scale - base * 0.08f);
            lines = wrapText(text, font, Math.max(1, Math.round(textAreaWidth / scale)));
        }
        guard = 0;
        while (lines.size() <= SHORT_TEXT_LINES && scale < maxScale && guard++ < 20) {
            float trial = Math.min(maxScale, scale + base * 0.08f);
            List<String> trialLines = wrapText(text, font, Math.max(1, Math.round(textAreaWidth / trial)));
            if (trialLines.size() > SHORT_TEXT_LINES) break;
            scale = trial;
            lines = trialLines;
        }
        float snapped = RenderUtils.pixelScale(scale);
        if (snapped != scale) {
            List<String> snappedLines = wrapText(text, font, Math.max(1, Math.round(textAreaWidth / snapped)));
            if (snappedLines.size() > Math.max(lines.size(), MAX_TEXT_LINES)) {
                float gui = RenderUtils.guiScale();
                snapped = Math.max(1.0f, (float) Math.floor(scale * gui)) / gui;
                snappedLines = wrapText(text, font, Math.max(1, Math.round(textAreaWidth / snapped)));
            }
            scale = snapped;
            lines = snappedLines;
        }
        return new TextLayout(lines, scale);
    }

    private void drawLayout(GuiGraphics context, Font font, TextLayout layout, float centerX, int top, int lineHeight, float alpha01) {
        int a = RenderUtils.alphaByte(config.getTextOpacity() * alpha01);
        if (a < RenderUtils.MIN_FONT_ALPHA) return;
        int textColor = (a << 24) | 0xFFFFFF;

        float gui = RenderUtils.guiScale();
        int pixel = Math.max(1, Math.round(layout.scale() * gui));
        context.pose().pushPose();
        context.pose().scale(1.0f / gui, 1.0f / gui, 1.0f);
        context.pose().translate(Math.round(centerX * gui), Math.round(top * gui), 0);
        context.pose().scale(pixel, pixel, 1.0f);
        List<String> lines = layout.lines();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineWidth = font.width(line);
            context.drawString(font, line, -lineWidth / 2, i * lineHeight, textColor, true);
        }
        context.pose().popPose();
    }

    private void drawProgress(GuiGraphics context, int centerX, int y, int height, float uiScale,
            float frac, float fillAlpha) {
        float guiScale = RenderUtils.guiScale();
        int texel = progressTexel(uiScale);
        int barWidth = PROGRESS_TEXTURE_WIDTH * texel;
        int barHeight = PROGRESS_TEXTURE_HEIGHT * texel;
        int x = centeredPixel(centerX, guiScale, barWidth);
        int top = centeredPixel(y + height / 2f, guiScale, barHeight);

        enterScreenPixels(context, guiScale);
        ResourceLocation texture = isNightmareOverlay ? NIGHTMARE_PROGRESS_TEXTURE : PROGRESS_TEXTURE;
        RenderHelper.blitTexture(context, texture, x, top, barWidth, barHeight, PROGRESS_TRACK_ALPHA * overlayAlpha);
        RenderHelper.blitTextureLeft(context, texture, x, top, barWidth, barHeight,
                barWidth * (1f - frac), fillAlpha);
        context.pose().popPose();
    }

    public static List<String> wrapText(String raw, Font font, int maxWidth) {
        List<String> lines = new ArrayList<>();
        String text = raw == null ? null : ChatFormatting.stripFormatting(raw);
        if (text == null || text.isEmpty()) return lines;

        StringBuilder currentLine = new StringBuilder();

        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;

            if (font.width(word) > maxWidth) {
                if (!currentLine.isEmpty()) {
                    lines.add(currentLine.toString());
                    currentLine.setLength(0);
                }
                breakByCharacters(word, font, maxWidth, lines, currentLine);
                continue;
            }

            String testLine = currentLine.isEmpty() ? word : currentLine + " " + word;
            if (font.width(testLine) <= maxWidth) {
                if (!currentLine.isEmpty()) currentLine.append(' ');
                currentLine.append(word);
            } else {
                lines.add(currentLine.toString());
                currentLine.setLength(0);
                currentLine.append(word);
            }
        }
        if (!currentLine.isEmpty()) lines.add(currentLine.toString());
        return lines;
    }

    private static void breakByCharacters(String word, Font font, int maxWidth, List<String> lines, StringBuilder tail) {
        StringBuilder chunk = new StringBuilder();
        int i = 0;
        while (i < word.length()) {
            int codePoint = word.codePointAt(i);
            int charCount = Character.charCount(codePoint);
            String character = word.substring(i, i + charCount);
            i += charCount;

            if (!chunk.isEmpty() && font.width(chunk + character) > maxWidth) {
                lines.add(chunk.toString());
                chunk.setLength(0);
            }
            chunk.append(character);
        }
        tail.append(chunk);
    }

    public boolean shouldHideCrosshair() {
        return presence.showing();
    }

    public boolean shouldHideChat() {
        return config.isHideChatWhenSleeping() && presence.showing();
    }

    public boolean shouldHideHudMessages() {
        return config.isHideHudMessagesWhenSleeping() && presence.showing();
    }
}
