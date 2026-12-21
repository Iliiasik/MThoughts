package mt.platform;

import mt.api.event.AchievementUnlockedEvent;
import mt.api.event.ComfortCalculatedEvent;
import mt.api.event.MvpDeterminedEvent;
import mt.api.event.NightCompletedEvent;
import mt.api.event.NightmareEvent;
import mt.api.event.RecordBrokenEvent;
import mt.api.event.SleepBlockedEvent;
import mt.api.event.WellRestedAppliedEvent;
import mt.api.event.WellRestedExpiredEvent;
import mt.common.NightResult;
import mt.server.WellRestedState;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgeBridges {

    private NeoForgeBridges() {}

    public static void install() {
        MTEvents.setBridge(new MTEvents.Bridge() {
            @Override
            public int comfortCalculated(ServerPlayer player, int level) {
                ComfortCalculatedEvent event = new ComfortCalculatedEvent(player, level);
                NeoForge.EVENT_BUS.post(event);
                return event.getLevel();
            }

            @Override
            public void nightmare(ServerPlayer player, int comfortLevel) {
                NeoForge.EVENT_BUS.post(new NightmareEvent(player, comfortLevel));
            }

            @Override
            public void wellRestedApplied(ServerPlayer player, int level, boolean mvp, int durationTicks) {
                NeoForge.EVENT_BUS.post(new WellRestedAppliedEvent(player, level, mvp, durationTicks));
            }

            @Override
            public void wellRestedExpired(ServerPlayer player) {
                NeoForge.EVENT_BUS.post(new WellRestedExpiredEvent(player));
            }

            @Override
            public void mvpDetermined(ServerPlayer mvp) {
                NeoForge.EVENT_BUS.post(new MvpDeterminedEvent(mvp));
            }

            @Override
            public boolean sleepBlocked(ServerPlayer player, int comfortLevel) {
                SleepBlockedEvent event = new SleepBlockedEvent(player, comfortLevel);
                NeoForge.EVENT_BUS.post(event);
                return event.isBlocked();
            }

            @Override
            public void recordBroken(ServerPlayer player, String stat, int value) {
                NeoForge.EVENT_BUS.post(new RecordBrokenEvent(player, stat, value));
            }

            @Override
            public void achievementUnlocked(ServerPlayer player, String id) {
                NeoForge.EVENT_BUS.post(new AchievementUnlockedEvent(player, id));
            }

            @Override
            public void nightCompleted(ServerPlayer player, NightResult result) {
                NeoForge.EVENT_BUS.post(new NightCompletedEvent(player, result));
            }
        });

        MTNetwork.setBridge(PacketDistributor::sendToPlayer);

        MTPlatform.setBridge(modId -> ModList.get().isLoaded(modId));
        MTPlatform.setLegacyCleaner(player -> WellRestedState.clearLegacy(player.getPersistentData()));
    }
}
