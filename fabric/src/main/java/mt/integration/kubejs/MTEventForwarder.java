package mt.integration.kubejs;

import mt.api.event.AchievementUnlockedCallback;
import mt.api.event.ComfortCalculatedCallback;
import mt.api.event.MvpDeterminedCallback;
import mt.api.event.NightCompletedCallback;
import mt.api.event.NightmareCallback;
import mt.api.event.RecordBrokenCallback;
import mt.api.event.SleepBlockedCallback;
import mt.api.event.WellRestedAppliedCallback;
import mt.api.event.WellRestedExpiredCallback;
import mt.integration.kubejs.event.AchievementUnlockedKubeEvent;
import mt.integration.kubejs.event.ComfortCalculatedKubeEvent;
import mt.integration.kubejs.event.MvpDeterminedKubeEvent;
import mt.integration.kubejs.event.NightCompletedKubeEvent;
import mt.integration.kubejs.event.NightmareKubeEvent;
import mt.integration.kubejs.event.RecordBrokenKubeEvent;
import mt.integration.kubejs.event.SleepBlockedKubeEvent;
import mt.integration.kubejs.event.WellRestedAppliedKubeEvent;
import mt.integration.kubejs.event.WellRestedExpiredKubeEvent;

final class MTEventForwarder {

    private MTEventForwarder() {}

    static void register() {
        WellRestedAppliedCallback.EVENT.register((player, level, mvp, durationTicks) ->
                MTKubeEvents.WELL_RESTED_APPLIED.post(new WellRestedAppliedKubeEvent(player, level, mvp, durationTicks)));
        WellRestedExpiredCallback.EVENT.register(player ->
                MTKubeEvents.WELL_RESTED_EXPIRED.post(new WellRestedExpiredKubeEvent(player)));
        NightmareCallback.EVENT.register((player, comfortLevel) ->
                MTKubeEvents.NIGHTMARE.post(new NightmareKubeEvent(player, comfortLevel)));
        MvpDeterminedCallback.EVENT.register(mvp ->
                MTKubeEvents.MVP_DETERMINED.post(new MvpDeterminedKubeEvent(mvp)));
        ComfortCalculatedCallback.EVENT.register((player, level) -> {
            ComfortCalculatedKubeEvent event = new ComfortCalculatedKubeEvent(player, level);
            MTKubeEvents.COMFORT_CALCULATED.post(event);
            return event.getLevel();
        });
        SleepBlockedCallback.EVENT.register((player, comfortLevel, blocked) -> {
            SleepBlockedKubeEvent event = new SleepBlockedKubeEvent(player, comfortLevel, blocked);
            MTKubeEvents.SLEEP_BLOCKED.post(event);
            return event.isBlocked();
        });
        RecordBrokenCallback.EVENT.register((player, stat, value) ->
                MTKubeEvents.RECORD_BROKEN.post(new RecordBrokenKubeEvent(player, stat, value)));
        AchievementUnlockedCallback.EVENT.register((player, id) ->
                MTKubeEvents.ACHIEVEMENT_UNLOCKED.post(new AchievementUnlockedKubeEvent(player, id)));
        NightCompletedCallback.EVENT.register((player, night) ->
                MTKubeEvents.NIGHT_COMPLETED.post(new NightCompletedKubeEvent(player, night)));
    }
}
