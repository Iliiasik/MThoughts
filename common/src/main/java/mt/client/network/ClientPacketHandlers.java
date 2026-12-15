package mt.client.network;

import mt.cache.ClientAchievementCache;
import mt.cache.ServerConfigCache;
import mt.client.MTClient;
import mt.client.manager.WellRestedClientState;
import mt.client.ui.config.MidnightThoughtsConfigScreen;
import mt.client.ui.hud.SleepingPlayersHud;
import mt.client.ui.tooltip.ComfortTooltip;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.ConfigRevisionPacket;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.DailySummaryPacket;
import mt.network.packet.MoonPhasePacket;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.network.packet.SleepingPlayersPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.network.packet.UserContentPacket;
import net.minecraft.client.Minecraft;

public class ClientPacketHandlers {

    public static void handleDailySummary(DailySummaryPacket packet) {
        if (MidnightThoughtsConfig.getInstance().isEnableDailySummaryScreen()) {
            MTClient.showSummary(packet.summaries());
        }
    }

    public static void handleSleepingPlayers(SleepingPlayersPacket packet) {
        SleepingPlayersHud.updateSleepingCount(packet.sleepingCount(), packet.totalPlayers());
    }

    public static void handleSleepState(PlayerSleepStatePacket packet) {
        WellRestedClientState.update(
                packet.active(), packet.level(), packet.ticksRemaining(),
                packet.totalTicks(), packet.nightmareMode(), packet.mvp()
        );
    }

    public static void handleUserContent(UserContentPacket packet) {
        if (MTClient.userContent() != null) {
            MTClient.userContent().applyServerContent(packet.content());
        }
    }

    public static void handleSyncAchievements(SyncAchievementsPacket packet) {
        ClientAchievementCache.apply(packet.achievements());
    }

    public static void handleSyncConfig(SyncConfigPacket packet) {
        ServerConfigCache.apply(packet);
    }

    public static void handleComfortInfo(ComfortInfoPacket packet) {
        ComfortTooltip.receive(packet);
    }

    public static void handleConfigSnapshot(ConfigSnapshotPacket packet) {
        if (Minecraft.getInstance().screen instanceof MidnightThoughtsConfigScreen screen) screen.onSnapshot(packet);
    }

    public static void handleConfigRevision(ConfigRevisionPacket packet) {
        if (Minecraft.getInstance().screen instanceof MidnightThoughtsConfigScreen screen) screen.onRevision(packet.revision());
    }

    public static void handleSaveConfigResult(SaveConfigResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof MidnightThoughtsConfigScreen screen) screen.onSaveResult(packet);
    }

    public static void handleMoonPhase(MoonPhasePacket packet) {
        if (MTClient.overlay() != null) {
            MTClient.overlay().setMoonPhase(packet.moonPhase());
        }
    }
}
