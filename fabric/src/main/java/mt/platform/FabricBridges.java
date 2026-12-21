package mt.platform;

import mt.api.event.AchievementUnlockedCallback;
import mt.api.event.ComfortCalculatedCallback;
import mt.api.event.MvpDeterminedCallback;
import mt.api.event.NightCompletedCallback;
import mt.api.event.NightmareCallback;
import mt.api.event.RecordBrokenCallback;
import mt.api.event.SleepBlockedCallback;
import mt.api.event.WellRestedAppliedCallback;
import mt.api.event.WellRestedExpiredCallback;
import mt.common.NightResult;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

public final class FabricBridges {

    private FabricBridges() {}

    public static void install() {
        MTEvents.setBridge(new MTEvents.Bridge() {
            @Override
            public int comfortCalculated(ServerPlayer player, int level) {
                return ComfortCalculatedCallback.EVENT.invoker().onComfortCalculated(player, level);
            }

            @Override
            public void nightmare(ServerPlayer player, int comfortLevel) {
                NightmareCallback.EVENT.invoker().onNightmare(player, comfortLevel);
            }

            @Override
            public void wellRestedApplied(ServerPlayer player, int level, boolean mvp, int durationTicks) {
                WellRestedAppliedCallback.EVENT.invoker().onWellRestedApplied(player, level, mvp, durationTicks);
            }

            @Override
            public void wellRestedExpired(ServerPlayer player) {
                WellRestedExpiredCallback.EVENT.invoker().onWellRestedExpired(player);
            }

            @Override
            public void mvpDetermined(ServerPlayer mvp) {
                MvpDeterminedCallback.EVENT.invoker().onMvpDetermined(mvp);
            }

            @Override
            public boolean sleepBlocked(ServerPlayer player, int comfortLevel) {
                return SleepBlockedCallback.EVENT.invoker().onSleepBlocked(player, comfortLevel, true);
            }

            @Override
            public void recordBroken(ServerPlayer player, String stat, int value) {
                RecordBrokenCallback.EVENT.invoker().onRecordBroken(player, stat, value);
            }

            @Override
            public void achievementUnlocked(ServerPlayer player, String id) {
                AchievementUnlockedCallback.EVENT.invoker().onAchievementUnlocked(player, id);
            }

            @Override
            public void nightCompleted(ServerPlayer player, NightResult result) {
                NightCompletedCallback.EVENT.invoker().onNightCompleted(player, result);
            }
        });

        MTNetwork.setBridge(ServerPlayNetworking::send);

        MTPlatform.setBridge(modId -> FabricLoader.getInstance().isModLoaded(modId));
    }
}
