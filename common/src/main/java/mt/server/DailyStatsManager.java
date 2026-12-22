package mt.server;

import mt.common.NightResult;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.DailySummaryPacket;
import mt.platform.MTEvents;
import mt.platform.MTNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DailyStatsManager {
    private static final Map<UUID, DailyPlayerStats> dailyStats = new ConcurrentHashMap<>();
    private static final Map<MinecraftServer, SleepTracker> sleepTrackers = new ConcurrentHashMap<>();
    private static Boolean counting;

    private static int day(MinecraftServer server) {
        return (int) Math.min(server.overworld().getDayTime() / 24000L, Integer.MAX_VALUE);
    }

    private static boolean statsNeeded() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.getInstance();
        return config.getSummary().enabled || config.getMvp().enabled || config.getExperience().enabled;
    }

    private static void switchCounting(MinecraftServer server) {
        boolean needed = statsNeeded();
        if (counting != null && counting == needed) return;
        counting = needed;
        if (needed) {
            server.getPlayerList().getPlayers().forEach(DailyStatsManager::statsOf);
        } else {
            dailyStats.clear();
            StatsStorage.forgetBases(server);
        }
    }

    public static void tick(MinecraftServer server) {
        switchCounting(server);
        sleepTrackers.computeIfAbsent(server, SleepTracker::new).tick();
    }

    @SuppressWarnings("resource")
    public static Integer sessionComfort(ServerPlayer player) {
        SleepTracker tracker = getSleepTracker(player.level().getServer());
        return tracker != null ? tracker.getSessionComfort(player.getUUID()) : null;
    }

    @SuppressWarnings("resource")
    public static int sleepComfort(ServerPlayer player) {
        SleepTracker tracker = getSleepTracker(player.level().getServer());
        Integer pinned = tracker != null ? tracker.getPinnedComfort(player.getUUID()) : null;
        return pinned != null ? pinned : ComfortCalculator.calculateComfortLevel(player);
    }

    public static SleepTracker getSleepTracker(MinecraftServer server) {
        return sleepTrackers.get(server);
    }

    private static DailyPlayerStats statsOf(ServerPlayer player) {
        return dailyStats.computeIfAbsent(player.getUUID(), id -> new DailyPlayerStats(player));
    }

    public static void showDailySummaryAndReset(MinecraftServer server, Set<UUID> sleepingPlayers) {
        boolean counted = statsNeeded();
        boolean summary = MidnightThoughtsConfig.getInstance().getSummary().enabled;
        List<Sleeper> sleepers = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (sleepingPlayers.contains(player.getUUID())) sleepers.add(Sleeper.of(server, player, counted));
        }
        if (sleepers.isEmpty()) return;

        String mvpName = AchievementCalculator.determineMvp(sleepers.stream().map(Sleeper::mvpData).toList());

        int day = day(server);
        List<DailySummaryPacket.PlayerDailySummary> summaries = new ArrayList<>();
        Map<UUID, List<String>> earned = new HashMap<>();
        for (Sleeper sleeper : summary ? sleepers : List.<Sleeper>of()) {
            List<String> achievements = AchievementCalculator.calculateAchievements(sleeper.delta(), sleeper.saved());
            earned.put(sleeper.player().getUUID(), achievements);
            StatsStorage.savePlayerStats(server, sleeper.player().getUUID(), sleeper.saved());
            boolean mvp = sleeper.name().equals(mvpName);
            summaries.add(sleeper.summary(mvp, achievements, day,
                    WellRestedEffect.levelFor(sleepComfort(sleeper.player()), mvp)));
        }

        DailySummaryPacket packet = new DailySummaryPacket(summaries);
        for (Sleeper sleeper : sleepers) {
            ServerPlayer player = sleeper.player();
            if (summary) MTNetwork.sendToPlayer(player, packet);
            if (sleeper.name().equals(mvpName)) {
                WellRestedEffect.applyMvpToPlayer(player);
                MTEvents.mvpDetermined(player);
            } else {
                WellRestedEffect.applyToPlayer(player, sleepComfort(player));
            }
            int experience = sleeper.experience();
            if (experience > 0) player.giveExperiencePoints(experience);
            if (counted) {
                DailyPlayerStats stats = statsOf(player);
                stats.captureCurrentStats(player);
                stats.saveToStorage(server);
            }
        }
        StatsStorage.flush();
        for (Sleeper sleeper : sleepers) {
            boolean mvp = sleeper.name().equals(mvpName);
            announce(sleeper, earned.getOrDefault(sleeper.player().getUUID(), List.of()));
            MTEvents.nightCompleted(sleeper.player(), sleeper.result(mvp, sleepComfort(sleeper.player())));
        }
    }

    private static void announce(Sleeper sleeper, List<String> achievements) {
        for (String id : achievements) {
            String stat = AchievementCalculator.recordStat(id);
            if (stat != null) {
                MTEvents.recordBroken(sleeper.player(), stat, AchievementCalculator.recordValue(stat, sleeper.saved()));
            } else {
                MTEvents.achievementUnlocked(sleeper.player(), id);
            }
        }
    }

    private record Sleeper(ServerPlayer player, String name, DailyPlayerStats.DailyDelta delta,
            StatsStorage.SavedPlayerStats saved) {

        static Sleeper of(MinecraftServer server, ServerPlayer player, boolean counted) {
            StatsStorage.SavedPlayerStats saved = counted ? StatsStorage.loadPlayerStats(server, player.getUUID()) : null;
            return new Sleeper(player, player.getName().getString(),
                    counted ? statsOf(player).calculateDelta(player) : DailyPlayerStats.DailyDelta.NONE,
                    saved != null ? saved : new StatsStorage.SavedPlayerStats());
        }

        AchievementCalculator.PlayerSummaryData mvpData() {
            return new AchievementCalculator.PlayerSummaryData(name, delta.blocksDestroyed(),
                    delta.distanceWalked(), delta.mobsKilled(), delta.deaths(), delta.jumps());
        }

        int experience() {
            return AchievementCalculator.experienceFor(mvpData());
        }

        NightResult result(boolean mvp, int comfort) {
            return new NightResult(delta.blocksDestroyed(), delta.distanceWalked(), delta.mobsKilled(), delta.deaths(),
                    delta.jumps(), delta.damageDealt(), comfort, WellRestedEffect.levelFor(comfort, mvp), mvp,
                    ComfortCalculator.isNightmare(comfort), experience());
        }

        DailySummaryPacket.PlayerDailySummary summary(boolean mvp, List<String> achievements, int day,
                int wellRestedLevel) {
            return new DailySummaryPacket.PlayerDailySummary(name, delta.blocksDestroyed(),
                    delta.distanceWalked(), delta.mobsKilled(), delta.deaths(), delta.jumps(),
                    delta.damageDealt(), day, mvp, achievements, experience(), wellRestedLevel);
        }
    }

    public static void onPlayerJoin(ServerPlayer player) {
        if (statsNeeded()) statsOf(player);
        markPlayerListChanged(player.server);
    }

    public static void onPlayerLeave(ServerPlayer player) {
        MinecraftServer server = player.server;
        DailyPlayerStats stats = dailyStats.remove(player.getUUID());
        if (stats != null && statsNeeded()) {
            stats.saveToStorage(server);
            StatsStorage.flush();
        }
        SleepTracker tracker = getSleepTracker(server);
        if (tracker != null) tracker.forgetPlayer(player.getUUID());
        markPlayerListChanged(server);
    }

    private static void markPlayerListChanged(MinecraftServer server) {
        SleepTracker tracker = getSleepTracker(server);
        if (tracker != null) tracker.markPlayerListChanged();
    }

    public static void onServerStop(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            DailyPlayerStats stats = dailyStats.get(player.getUUID());
            if (stats != null && statsNeeded()) {
                stats.saveToStorage(server);
            }
        }
        StatsStorage.unload();
        ComfortCalculator.clearCache();
        WellRestedBuffs.clearCache();
        dailyStats.clear();
        sleepTrackers.remove(server);
        counting = null;
    }
}
