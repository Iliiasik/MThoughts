package mt.client.ui.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import mt.client.ui.engine.RenderUtils;
import mt.client.ui.summary.SummaryConstants;
import mt.client.ui.summary.ThemeColors;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

public class SleepingPlayersHud {
    private static final int TEXTURE_WIDTH = SummaryConstants.SLEEPING_HUD_TEXTURE_WIDTH;
    private static final int TEXTURE_HEIGHT = SummaryConstants.SLEEPING_HUD_TEXTURE_HEIGHT;

    private static int sleepingCount = 0;
    private static int totalPlayers = 0;
    private static float displayAlpha = 0.0f;
    private static long lastRenderTime = 0L;
    private static final float FADE_DURATION_MS = 160.0f;
    private static final float MAX_FRAME_DELTA_MS = 100.0f;
    private static final int GOOD_EFFECTS_BOTTOM = 25;
    private static final int BAD_EFFECTS_BOTTOM = 51;
    private static final int EFFECTS_GAP = 4;

    public static void updateSleepingCount(int sleeping, int total) {
        sleepingCount = sleeping;
        totalPlayers = total;
    }

    public static void reset() {
        sleepingCount = 0;
        totalPlayers = 0;
        displayAlpha = 0.0f;
        lastRenderTime = 0L;
    }

    static boolean wantsToShow() {
        return sleepingCount > 0 && totalPlayers > 0;
    }

    static float advance(float alpha, boolean show, float step) {
        return show ? Math.min(1.0f, alpha + step) : Math.max(0.0f, alpha - step);
    }

    static float fadeStep(long now, long previous) {
        if (previous <= 0L) return 1.0f / FADE_DURATION_MS * 16.0f;
        float delta = Mth.clamp(now - previous, 0.0f, MAX_FRAME_DELTA_MS);
        return delta / FADE_DURATION_MS;
    }

    static int left(boolean onTheRight, int screenWidth, int hudWidth, int margin) {
        return onTheRight ? screenWidth - margin - hudWidth : margin;
    }

    static int top(boolean onTheRight, boolean goodEffects, boolean badEffects, int margin) {
        if (!onTheRight || !goodEffects && !badEffects) return margin;
        return Math.max(margin, (badEffects ? BAD_EFFECTS_BOTTOM : GOOD_EFFECTS_BOTTOM) + EFFECTS_GAP);
    }

    private static boolean showsEffects(Player player, boolean beneficial) {
        for (MobEffectInstance effect : player.getActiveEffects()) {
            if (effect.showIcon() && effect.getEffect().value().isBeneficial() == beneficial) return true;
        }
        return false;
    }

    public static void render(GuiGraphics context, int screenWidth, int screenHeight) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        if (MidnightThoughtsConfig.getInstance().isHideSleepingPlayersHud()) {
            return;
        }

        long now = Util.getMillis();
        displayAlpha = advance(displayAlpha, wantsToShow(), fadeStep(now, lastRenderTime));
        lastRenderTime = now;

        if (displayAlpha <= 0.01f) {
            return;
        }

        Font textRenderer = client.font;

        float scale = Mth.clamp(Math.min(screenWidth / 1920.0f, screenHeight / 1080.0f), 0.8f, 1.5f);

        int hudScale = Math.max(1, Math.round(55 * scale / TEXTURE_HEIGHT));
        int hudHeight = TEXTURE_HEIGHT * hudScale;
        int hudWidth = TEXTURE_WIDTH * hudScale;
        int margin = Math.round(10 * scale);
        boolean onTheRight = MidnightThoughtsConfig.HUD_POSITION_RIGHT
                .equals(MidnightThoughtsConfig.getInstance().getSleepingPlayersHudPosition());
        int hudX = left(onTheRight, screenWidth, hudWidth, margin);
        int hudY = top(onTheRight, showsEffects(client.player, true), showsEffects(client.player, false), margin);

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, displayAlpha);
        RenderSystem.enableBlend();

        context.blit(SummaryConstants.getSleepingHudTexture(), hudX, hudY, hudWidth, hudHeight,
                0.0f, 0.0f, TEXTURE_WIDTH, TEXTURE_HEIGHT, TEXTURE_WIDTH, TEXTURE_HEIGHT);

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();

        renderText(context, textRenderer, hudX, hudY, hudWidth, hudHeight, scale);
    }

    private static void renderText(GuiGraphics context, Font textRenderer, int hudX, int hudY, int hudWidth, int hudHeight, float scale) {
        String sleepText = sleepingCount + " / " + totalPlayers;
        String titleText = Component.translatable("midnightthoughts.hud.sleeping").getString();

        ThemeColors.TextStyle style = ThemeColors.current().sleepingHud();
        int textColor = style.argb(displayAlpha);

        float textScale = RenderUtils.pixelScale(scale * 1.1f);
        int titleWidth = RenderUtils.scaledWidth(textRenderer, titleText, textScale);
        int titleX = RenderUtils.centeredX(hudX, hudWidth, titleWidth);
        int titleY = hudY + Math.round(hudHeight * (14.0f / 55.0f));

        RenderUtils.renderScaledText(context, textRenderer, titleText, titleX, titleY, textColor, textScale, style.shadow());

        int sleepTextWidth = RenderUtils.scaledWidth(textRenderer, sleepText, textScale);
        int sleepX = RenderUtils.centeredX(hudX, hudWidth, sleepTextWidth);
        int sleepY = hudY + Math.round(hudHeight * (32.0f / 55.0f));

        RenderUtils.renderScaledText(context, textRenderer, sleepText, sleepX, sleepY, textColor, textScale, style.shadow());
    }
}
