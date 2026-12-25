package mt.server;

import mt.config.MidnightThoughtsConfig;
import mt.network.packet.PlayerSleepStatePacket;
import mt.platform.MTNetwork;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerSleepStateSync {
    private static final int RESYNC_INTERVAL_TICKS = 20;
    private static final Map<UUID, Snapshot> lastSent = new ConcurrentHashMap<>();

    private record Snapshot(boolean active, int level, int totalTicks, int phase,
            boolean nightmare, boolean mvp, long lastSendTick) {
        boolean idle() {
            return !active && level == 0 && totalTicks == 0 && phase == 0 && !nightmare && !mvp;
        }

        boolean sameState(boolean active, int level, int totalTicks, int phase, boolean nightmare, boolean mvp) {
            return this.active == active && this.level == level && this.totalTicks == totalTicks
                    && this.phase == phase && this.nightmare == nightmare && this.mvp == mvp;
        }
    }

    private PlayerSleepStateSync() {}

    @SuppressWarnings("resource")
    public static void sync(ServerPlayer player) {
        UUID uuid = player.getUUID();
        Snapshot prev = lastSent.get(uuid);
        if (prev != null && prev.idle() && WellRestedEffect.isClear(player) && DailyStatsManager.sessionComfort(player) == null) {
            return;
        }
        boolean active = WellRestedEffect.hasEffect(player);
        int level = WellRestedEffect.getLevel(player);
        int ticksRemaining = WellRestedEffect.getTicksRemaining(player);
        int totalTicks = active ? WellRestedEffect.getTotalDurationTicksForPlayer(player) : 0;
        int phase = WellRestedEffect.getCurrentPhase(player);
        Integer sessionComfort = DailyStatsManager.sessionComfort(player);
        boolean nightmare = sessionComfort != null && ComfortCalculator.isNightmare(sessionComfort);
        boolean mvp = WellRestedEffect.isMvp(player);

        long now = player.level().getGameTime();

        boolean stateChanged = prev == null || !prev.sameState(active, level, totalTicks, phase, nightmare, mvp);
        boolean resyncDue = !MidnightThoughtsConfig.getInstance().getUi().hideWellRestedHud
                && (prev == null || (now - prev.lastSendTick()) >= RESYNC_INTERVAL_TICKS);

        if (stateChanged || (active && resyncDue)) {
            MTNetwork.sendToPlayer(player,
                    new PlayerSleepStatePacket(active, level, ticksRemaining, totalTicks, nightmare, mvp));
            lastSent.put(uuid, new Snapshot(active, level, totalTicks, phase, nightmare, mvp, now));
        }
    }

    public static void clear(UUID uuid) {
        lastSent.remove(uuid);
    }
}
