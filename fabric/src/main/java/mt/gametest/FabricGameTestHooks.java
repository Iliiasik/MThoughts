package mt.gametest;

import mt.api.event.AchievementUnlockedCallback;
import mt.api.event.ComfortCalculatedCallback;
import mt.api.event.MvpDeterminedCallback;
import mt.api.event.NightCompletedCallback;
import mt.api.event.NightmareCallback;
import mt.api.event.RecordBrokenCallback;
import mt.api.event.SleepBlockedCallback;
import mt.api.event.WellRestedAppliedCallback;
import mt.api.event.WellRestedExpiredCallback;
import mt.server.ComfortCalculator;
import net.minecraft.gametest.framework.GameTestRegistry;

public final class FabricGameTestHooks {

    private FabricGameTestHooks() {}

    public static void register() {
        TestHarness.setLoaderName("Fabric");
        GameTestRegistry.register(MTGameTests.class);
        ComfortCalculatedCallback.EVENT.register((player, level) -> {
            int result = level + ApiEventLog.comfortBonus();
            ApiEventLog.record("comfort", player, result, false, 0);
            if (ApiEventLog.askComfortInside()) {
                ApiEventLog.record("comfort_inner", player, ComfortCalculator.calculateComfortLevel(player), false, 0);
            }
            return result;
        });
        NightmareCallback.EVENT.register((player, comfortLevel) ->
                ApiEventLog.record("nightmare", player, comfortLevel, false, 0));
        WellRestedAppliedCallback.EVENT.register((player, level, mvp, durationTicks) ->
                ApiEventLog.record("applied", player, level, mvp, durationTicks));
        WellRestedExpiredCallback.EVENT.register(player ->
                ApiEventLog.record("expired", player, 0, false, 0));
        MvpDeterminedCallback.EVENT.register(mvp ->
                ApiEventLog.record("mvp", mvp, 0, true, 0));
        SleepBlockedCallback.EVENT.register((player, comfortLevel, blocked) -> {
            ApiEventLog.record("sleep_blocked", player, comfortLevel, blocked, 0);
            return blocked && !ApiEventLog.allowBlockedSleep();
        });
        RecordBrokenCallback.EVENT.register((player, stat, value) ->
                ApiEventLog.record("record", player, value, false, 0, stat));
        AchievementUnlockedCallback.EVENT.register((player, id) ->
                ApiEventLog.record("achievement", player, 0, false, 0, id));
        NightCompletedCallback.EVENT.register((player, night) -> ApiEventLog.record("night", player, night.wellRestedLevel(),
                night.mvp(), night.mobsKilled(), night.nightmare() ? "nightmare" : "calm"));
    }
}
