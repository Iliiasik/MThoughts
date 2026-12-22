package mt.client;

import mt.cache.ClientAchievementCache;
import mt.cache.ServerConfigCache;
import mt.client.manager.SleepStateManager;
import mt.client.manager.WellRestedClientState;
import mt.client.render.SleepOverlayRenderer;
import mt.client.repository.SlideRepository;
import mt.client.service.SlideService;
import mt.client.service.UserContentLoader;
import mt.client.ui.hud.SleepingPlayersHud;
import mt.client.ui.hud.WellRestedHud;
import mt.client.ui.summary.DailySummaryScreen;
import mt.client.ui.tooltip.ComfortTooltip;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.DailySummaryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.List;

public final class MTClient {

    private static SlideRepository slideRepository;
    private static SleepStateManager sleepStateManager;
    private static SleepOverlayRenderer overlayRenderer;
    private static UserContentLoader userContentLoader;
    private static List<DailySummaryPacket.PlayerDailySummary> pendingSummary;

    private MTClient() {}

    public static void init() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.getInstance();
        slideRepository = new SlideRepository();
        userContentLoader = new UserContentLoader();

        SlideService slideService = new SlideService(slideRepository, userContentLoader, config);
        sleepStateManager = new SleepStateManager();
        overlayRenderer = new SleepOverlayRenderer(sleepStateManager, slideService, config);
    }

    public static SleepOverlayRenderer overlay() {
        return overlayRenderer;
    }

    public static UserContentLoader userContent() {
        return userContentLoader;
    }

    public static void showSummary(List<DailySummaryPacket.PlayerDailySummary> summaries) {
        pendingSummary = summaries;
    }

    public static void tick(LocalPlayer player) {
        if (player == null || sleepStateManager == null) return;
        sleepStateManager.tick(player.isSleeping());
        overlayRenderer.tick();
        ComfortTooltip.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (pendingSummary != null && !player.isSleeping() && minecraft.screen == null) {
            minecraft.setScreen(new DailySummaryScreen(pendingSummary));
            pendingSummary = null;
        }
    }

    public static void renderSleepOverlay(GuiGraphics graphics) {
        if (overlayRenderer == null || Minecraft.getInstance().player == null) return;
        overlayRenderer.render(graphics, graphics.guiWidth(), graphics.guiHeight());
    }

    public static void renderWellRestedHud(GuiGraphics graphics) {
        if (isHudHidden()) return;
        WellRestedHud.render(graphics, graphics.guiWidth(), graphics.guiHeight());
    }

    public static void renderSleepingPlayersHud(GuiGraphics graphics) {
        if (isHudHidden() || Minecraft.getInstance().getDebugOverlay().showDebugScreen()) return;
        SleepingPlayersHud.render(graphics, graphics.guiWidth(), graphics.guiHeight());
    }

    public static void renderComfortTooltip(GuiGraphics graphics) {
        if (isHudHidden()) return;
        ComfortTooltip.render(graphics);
    }

    private static boolean isHudHidden() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null || minecraft.options.hideGui;
    }

    public static void reloadSlides(ResourceManager manager) {
        if (slideRepository == null) return;
        slideRepository.clearCache();
        if (MidnightThoughtsConfig.getInstance().isEnableOverlay()) slideRepository.loadAllSlides(manager);
    }

    public static void onDisconnect() {
        pendingSummary = null;
        ServerConfigCache.clear();
        ClientAchievementCache.clear();
        WellRestedClientState.reset();
        SleepingPlayersHud.reset();
        ComfortTooltip.reset();
        if (userContentLoader != null) {
            userContentLoader.clearServerContent();
        }
    }
}
