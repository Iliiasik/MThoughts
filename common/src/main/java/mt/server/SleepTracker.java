package mt.server;

import mt.config.MidnightThoughtsConfig;
import mt.network.packet.SleepingPlayersPacket;
import mt.platform.MTEvents;
import mt.platform.MTNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SleepTracker {
    private final MinecraftServer server;
    private int lastSleepingCount = -1;
    private int lastTotalPlayers = -1;
    private boolean wasNight = false;
    private final Set<UUID> playersWhoSlept = new HashSet<>();
    private final Set<UUID> wakeVoluntarily = new HashSet<>();
    private final Set<UUID> asleepInFrozenTime = new HashSet<>();
    private final Map<UUID, Integer> pinnedComfort = new HashMap<>();
    private final Map<UUID, Integer> pendingSleep = new HashMap<>();

    public SleepTracker(MinecraftServer server) {
        this.server = server;
    }

    @SuppressWarnings("resource")
    public void tick() {
        ServerLevel overworld = server.getLevel(Level.OVERWORLD);
        if (overworld == null) return;

        boolean isDay = overworld.isDay();

        boolean hasPendingSleep = !pendingSleep.isEmpty();
        int sleepingCount = 0;
        int totalPlayers = 0;
        boolean sleeperStillInBed = false;
        asleepInFrozenTime.clear();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean sleeping = player.isSleeping();
            if (hasPendingSleep) confirmSleepAttempt(player, sleeping);
            if (!isDay && sleeping) {
                playersWhoSlept.add(player.getUUID());
            }
            if (sleeping && hasFrozenTime(player.level(), overworld)) {
                asleepInFrozenTime.add(player.getUUID());
            } else if (sleeping && playersWhoSlept.contains(player.getUUID())) {
                sleeperStillInBed = true;
            }
            if (player.level() != overworld) continue;
            if (sleeping) sleepingCount++;
            if (!player.isSpectator()) totalPlayers++;
        }

        if (MidnightThoughtsConfig.getInstance().getUi().hideSleepingPlayersHud) {
            markPlayerListChanged();
        } else if (sleepingCount != lastSleepingCount || totalPlayers != lastTotalPlayers) {
            sendSleepingCountToAllPlayers(sleepingCount, totalPlayers);
            lastSleepingCount = sleepingCount;
            lastTotalPlayers = totalPlayers;
        }

        if (!isDay) {
            wasNight = true;
        } else if (wasNight && !sleeperStillInBed) {
            wasNight = false;
            Set<UUID> slept = new HashSet<>(playersWhoSlept);
            slept.removeAll(wakeVoluntarily);
            slept.removeAll(asleepInFrozenTime);
            playersWhoSlept.retainAll(asleepInFrozenTime);
            wakeVoluntarily.clear();
            DailyStatsManager.showDailySummaryAndReset(server, slept);
            pinnedComfort.keySet().retainAll(asleepInFrozenTime);
            pendingSleep.keySet().retainAll(asleepInFrozenTime);
        }
    }

    private static boolean hasFrozenTime(Level level, ServerLevel overworld) {
        return level != overworld && level.dimensionType().hasFixedTime();
    }

    public void markPlayerListChanged() {
        lastSleepingCount = -1;
        lastTotalPlayers = -1;
    }

    @SuppressWarnings("resource")
    public void markPlayerWoke(ServerPlayer player) {
        if (player.level().isDay()) return;
        wakeVoluntarily.add(player.getUUID());
    }

    public void markSleepAttempt(UUID uuid, int comfortLevel) {
        pendingSleep.put(uuid, comfortLevel);
    }

    private void confirmSleepAttempt(ServerPlayer player, boolean sleeping) {
        Integer comfortLevel = pendingSleep.remove(player.getUUID());
        if (comfortLevel == null || !sleeping) return;

        wakeVoluntarily.remove(player.getUUID());
        pinnedComfort.put(player.getUUID(), comfortLevel);
        if (ComfortCalculator.isNightmare(comfortLevel)) {
            MTEvents.nightmare(player, comfortLevel);
        }
    }

    public Integer getPinnedComfort(UUID uuid) {
        return pinnedComfort.get(uuid);
    }

    public Integer getSessionComfort(UUID uuid) {
        Integer pending = pendingSleep.get(uuid);
        return pending != null ? pending : pinnedComfort.get(uuid);
    }

    public void finishSleepOutsideOverworld(Set<UUID> sleepers) {
        if (sleepers.isEmpty()) return;
        DailyStatsManager.showDailySummaryAndReset(server, sleepers);
        sleepers.forEach(this::forgetPlayer);
    }

    public void forgetPlayer(UUID uuid) {
        pinnedComfort.remove(uuid);
        pendingSleep.remove(uuid);
        wakeVoluntarily.remove(uuid);
        playersWhoSlept.remove(uuid);
    }

    private void sendSleepingCountToAllPlayers(int sleeping, int total) {
        MTNetwork.sendToAll(server, new SleepingPlayersPacket(sleeping, total));
    }
}
