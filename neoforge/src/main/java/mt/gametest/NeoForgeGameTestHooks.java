package mt.gametest;

import mt.api.event.AchievementUnlockedEvent;
import mt.api.event.ComfortCalculatedEvent;
import mt.api.event.MvpDeterminedEvent;
import mt.api.event.NightCompletedEvent;
import mt.api.event.NightmareEvent;
import mt.api.event.RecordBrokenEvent;
import mt.api.event.SleepBlockedEvent;
import mt.api.event.WellRestedAppliedEvent;
import mt.api.event.WellRestedExpiredEvent;
import mt.server.ComfortCalculator;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.function.Consumer;

public final class NeoForgeGameTestHooks {

    private NeoForgeGameTestHooks() {}

    public static void register(IEventBus modEventBus) {
        TestHarness.setLoaderName("NeoForge");
        List<MTGameTests.Entry> entries = MTGameTests.entries();
        modEventBus.addListener(RegisterEvent.class, event -> event.register(Registries.TEST_FUNCTION,
                helper -> entries.forEach(entry -> helper.register(entry.id(), entry.function()))));
        modEventBus.addListener(RegisterGameTestsEvent.class,
                event -> entries.forEach(entry -> event.registerTest(entry.id(), entry.instance(event.registerEnvironment(entry.environmentId())))));
        listen(ComfortCalculatedEvent.class, e -> {
            e.setLevel(e.getLevel() + ApiEventLog.comfortBonus());
            ApiEventLog.record("comfort", e.getPlayer(), e.getLevel(), false, 0);
            if (ApiEventLog.askComfortInside()) {
                ApiEventLog.record("comfort_inner", e.getPlayer(), ComfortCalculator.calculateComfortLevel(e.getPlayer()), false, 0);
            }
        });
        listen(NightmareEvent.class,
                e -> ApiEventLog.record("nightmare", e.getPlayer(), e.getComfortLevel(), false, 0));
        listen(WellRestedAppliedEvent.class,
                e -> ApiEventLog.record("applied", e.getPlayer(), e.getLevel(), e.isMvp(), e.getDurationTicks()));
        listen(WellRestedExpiredEvent.class,
                e -> ApiEventLog.record("expired", e.getPlayer(), 0, false, 0));
        listen(MvpDeterminedEvent.class,
                e -> ApiEventLog.record("mvp", e.getMvp(), 0, true, 0));
        listen(SleepBlockedEvent.class, e -> {
            ApiEventLog.record("sleep_blocked", e.getPlayer(), e.getComfortLevel(), e.isBlocked(), 0);
            if (ApiEventLog.allowBlockedSleep()) e.setBlocked(false);
        });
        listen(RecordBrokenEvent.class,
                e -> ApiEventLog.record("record", e.getPlayer(), e.getValue(), false, 0, e.getStat()));
        listen(AchievementUnlockedEvent.class,
                e -> ApiEventLog.record("achievement", e.getPlayer(), 0, false, 0, e.getId()));
        listen(NightCompletedEvent.class, e -> ApiEventLog.record("night", e.getPlayer(), e.getNight().wellRestedLevel(),
                e.getNight().mvp(), e.getNight().mobsKilled(), e.getNight().nightmare() ? "nightmare" : "calm"));
    }

    private static <T extends Event> void listen(Class<T> type, Consumer<T> listener) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, listener);
    }
}
