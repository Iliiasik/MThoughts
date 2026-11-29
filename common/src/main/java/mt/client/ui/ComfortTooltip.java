package mt.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import mt.client.ui.summary.SummaryConstants;
import mt.client.ui.summary.ThemeColors;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.RequestComfortPacket;
import mt.platform.MTClientNetwork;
import mt.server.ComfortCalculator;
import mt.server.WellRestedEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ComfortTooltip {
    private static final String KEY = "midnightthoughts.comfort.";
    private static final int REQUEST_INTERVAL = 20;
    private static final int RETRY_INTERVAL = 5;
    private static final long FRESH_MS = 2500;
    private static final float FADE_MS = 150.0f;
    private static final float MISSING_MIX = 0.55f;
    private static final int FALLBACK_BACKGROUND = 0x808080;
    private static final Map<ResourceLocation, Integer> BACKGROUNDS = new HashMap<>();
    private static final int INSET = SummaryConstants.TOOLTIP_BORDER + 4;
    private static final int DIVIDER_GAP = 4;
    private static final float DIVIDER_ALPHA = 0.35f;
    private static final int TITLE_PIPS_GAP = 6;
    private static final int PIP_SIZE = 7;
    private static final int PIP_GAP = 2;
    private static final int PIP_TOP = 0;
    private static final int MIN_FONT_ALPHA = 4;
    private static final float MIN_VISIBLE = 0.1f;
    private static final float FRONT_Z = 1.0f;
    private static final float SHADOW_Z = 0.5f;
    private static final int CROSSHAIR_GAP = 10;

    private static final Logger LOGGER = LoggerFactory.getLogger("MidnightThoughts");

    private static boolean failed;
    private static BlockPos target;
    private static int sinceRequest;
    private static ComfortInfoPacket info;
    private static long receivedAt;
    private static Layout shown;
    private static float alpha;
    private static long last = System.currentTimeMillis();

    private ComfortTooltip() {}

    public static void tick() {
        if (failed) return;
        try {
            update();
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    private static void fail(RuntimeException exception) {
        failed = true;
        reset();
        LOGGER.error("The bed comfort tooltip ran into an error and is off until the game restarts", exception);
    }

    private static void update() {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos bed = wanted(minecraft) ? bedAt(minecraft) : null;
        if (bed == null) {
            target = null;
            return;
        }
        if (!bed.equals(target)) {
            target = bed;
            if (info != null && !info.pos().equals(bed)) info = null;
            sinceRequest = REQUEST_INTERVAL;
        }
        boolean waiting = info == null || System.currentTimeMillis() - receivedAt >= FRESH_MS;
        if (++sinceRequest >= (waiting ? RETRY_INTERVAL : REQUEST_INTERVAL)) {
            sinceRequest = 0;
            MTClientNetwork.sendToServer(new RequestComfortPacket(bed));
        }
    }

    public static void receive(ComfortInfoPacket packet) {
        if (failed || !packet.pos().equals(target)) return;
        try {
            shown = layout(packet);
            info = packet;
            receivedAt = System.currentTimeMillis();
        } catch (RuntimeException exception) {
            fail(exception);
        }
    }

    public static void reset() {
        BACKGROUNDS.clear();
        target = null;
        info = null;
        shown = null;
        alpha = 0.0f;
    }

    private static boolean wanted(Minecraft minecraft) {
        return minecraft.screen == null && minecraft.player != null && !minecraft.player.isSleeping()
                && minecraft.options.keyShift.isDown()
                && MidnightThoughtsConfig.getInstance().getUi().showComfortTooltip;
    }

    private static BlockPos bedAt(Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || minecraft.level == null) {
            return null;
        }
        return ComfortCalculator.bedOrigin(minecraft.level.getBlockState(hit.getBlockPos()), hit.getBlockPos());
    }

    private static Layout layout(ComfortInfoPacket packet) {
        int level = Mth.clamp(packet.total(), 0, WellRestedEffect.MAX_LEVEL);
        String title = Component.translatable(KEY + "title").getString();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < packet.weights().size() && i < ComfortCalculator.CATEGORY_NAMES.length; i++) {
            int weight = packet.weights().get(i);
            boolean found = packet.has(i);
            if (weight == 0 || weight < 0 && !found) continue;
            String name = Component.translatable(KEY + ComfortCalculator.CATEGORY_NAMES[i]).getString();
            rows.add(new Row((weight > 0 ? "+" : "") + weight + "  " + name, found));
        }
        String status = packet.sleepBlocked() ? "blocked" : packet.nightmare() ? "nightmare" : "calm";
        return new Layout(title, level, rows, Component.translatable(KEY + status).getString());
    }

    public static void render(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        boolean visible = target != null && info != null && now - receivedAt < FRESH_MS;
        float step = (now - last) / FADE_MS;
        last = now;
        alpha = visible ? Math.min(1.0f, alpha + step) : Math.max(0.0f, alpha - step);
        float shownAlpha = alpha * alpha * (3.0f - 2.0f * alpha);
        if (failed || shownAlpha < MIN_VISIBLE || shown == null || minecraft.options.hideGui) return;

        Font font = minecraft.font;
        double guiScale = minecraft.getWindow().getGuiScale();
        float titleScale = (float) ((guiScale + 1) / guiScale);
        int pipsWidth = WellRestedEffect.MAX_LEVEL * (PIP_SIZE + PIP_GAP) - PIP_GAP;
        float titleWidth = (font.width(shown.title()) + TITLE_PIPS_GAP + pipsWidth) * titleScale;
        float titleHeight = font.lineHeight * titleScale;
        int rowStep = font.lineHeight + 1;
        int contentWidth = (int) Math.ceil(titleWidth);
        for (Row row : shown.rows()) contentWidth = Math.max(contentWidth, font.width(row.text()));
        contentWidth = Math.max(contentWidth, font.width(shown.status()));
        int rowsHeight = shown.rows().size() * rowStep - 1;
        float dividers = (DIVIDER_GAP * 2 + 1) * 2;
        int width = contentWidth + INSET * 2;
        int height = (int) Math.ceil(INSET * 2 + titleHeight + dividers + rowsHeight + font.lineHeight);
        Placement place = place(graphics.guiWidth(), graphics.guiHeight(), width, height);
        int x = place.x();
        int y = place.y();

        ThemeColors.TextStyle style = ThemeColors.current().tooltip();
        int dim = mix(style.color(), background());
        int left = x + INSET;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        RenderHelper.blitNineSlice(graphics, SummaryConstants.getTooltipTexture(), x, y, width, height,
                SummaryConstants.TOOLTIP_TEXTURE_WIDTH, SummaryConstants.TOOLTIP_TEXTURE_HEIGHT,
                SummaryConstants.TOOLTIP_BORDER, 1, shownAlpha);

        float top = y + INSET;
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(titleScale, titleScale, 1.0f);
        text(graphics, font, shown.title(), 0, style.color(), style.shadow(), shownAlpha);
        int pipX = font.width(shown.title()) + TITLE_PIPS_GAP;
        for (int i = 0; i < WellRestedEffect.MAX_LEVEL; i++) {
            RenderHelper.blitTexture(graphics, SummaryConstants.getComfortTexture(i < shown.level()),
                    pipX + i * (PIP_SIZE + PIP_GAP), PIP_TOP, PIP_SIZE, PIP_SIZE, shownAlpha);
        }
        graphics.pose().popPose();
        top += titleHeight;

        top = divider(graphics, style, left, top, contentWidth, shownAlpha);
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        for (int i = 0; i < shown.rows().size(); i++) {
            Row row = shown.rows().get(i);
            text(graphics, font, row.text(), i * rowStep, row.found() ? style.color() : dim, style.shadow(), shownAlpha);
        }
        graphics.pose().popPose();
        top += rowsHeight;

        top = divider(graphics, style, left, top, contentWidth, shownAlpha);
        graphics.pose().pushPose();
        graphics.pose().translate(left + (contentWidth - font.width(shown.status())) / 2.0f, top, 0);
        text(graphics, font, shown.status(), 0, style.color(), style.shadow(), shownAlpha);
        graphics.pose().popPose();
        graphics.pose().popPose();
    }

    private static float divider(GuiGraphics graphics, ThemeColors.TextStyle style, int left, float top, int width, float alpha) {
        float lineY = top + DIVIDER_GAP;
        graphics.pose().pushPose();
        graphics.pose().translate(left, lineY, 0);
        graphics.fill(0, 0, width, 1, style.argb(alpha * DIVIDER_ALPHA));
        graphics.pose().popPose();
        return lineY + 1 + DIVIDER_GAP;
    }

    private static void text(GuiGraphics graphics, Font font, String text, int y, int rgb, boolean shadow,
                             float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < MIN_FONT_ALPHA) return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, FRONT_Z);
        graphics.drawString(font, text, 0, y, a << 24 | rgb, false);
        if (shadow) {
            graphics.pose().translate(0, 0, SHADOW_Z - FRONT_Z);
            graphics.drawString(font, text, 1, y + 1, a << 24 | shadowOf(rgb), false);
        }
        graphics.pose().popPose();
    }

    private static int background() {
        return BACKGROUNDS.computeIfAbsent(SummaryConstants.getTooltipTexture(), ComfortTooltip::centerColor);
    }

    private static int centerColor(ResourceLocation texture) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(texture);
             NativeImage image = NativeImage.read(stream)) {
            int abgr = image.getPixelRGBA(image.getWidth() / 2, image.getHeight() / 2);
            return (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | abgr >> 16 & 0xFF;
        } catch (IOException exception) {
            return FALLBACK_BACKGROUND;
        }
    }

    private static int mix(int from, int to) {
        int r = channel(from >> 16, to >> 16);
        int g = channel(from >> 8, to >> 8);
        int b = channel(from, to);
        return r << 16 | g << 8 | b;
    }

    private static int channel(int from, int to) {
        int a = from & 0xFF;
        return Math.round(a + ((to & 0xFF) - a) * MISSING_MIX);
    }

    private static int shadowOf(int rgb) {
        return (rgb & 0xFCFCFC) >> 2;
    }

    private static Placement place(int screenWidth, int screenHeight, int width, int height) {
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;
        int middleY = Math.max(INSET, Math.min(screenHeight - INSET - height, centerY - height / 2));
        boolean fitsTall = height <= screenHeight - INSET * 2;
        int above = centerY - CROSSHAIR_GAP - height;
        if (above >= INSET && width <= screenWidth - INSET * 2) return new Placement(centerX - width / 2, above);
        int right = centerX + CROSSHAIR_GAP;
        if (fitsTall && right + width <= screenWidth - INSET) return new Placement(right, middleY);
        int left = centerX - CROSSHAIR_GAP - width;
        if (fitsTall && left >= INSET) return new Placement(left, middleY);
        int below = centerY + CROSSHAIR_GAP;
        if (below + height <= screenHeight - INSET) return new Placement(centerX - width / 2, below);
        return new Placement(Math.max(INSET, screenWidth - INSET - width), INSET);
    }

    private record Placement(int x, int y) {}

    private record Row(String text, boolean found) {}

    private record Layout(String title, int level, List<Row> rows, String status) {}
}
