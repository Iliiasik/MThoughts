package mt.server;

import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.MoonPhasePacket;
import mt.network.packet.RequestComfortPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.platform.MTEvents;
import mt.platform.MTNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class MTServer {

    private MTServer() {}

    public static void init() {
        MidnightThoughtsConfig.getInstance();
        AchievementLoader.load();
        UserContentInitializer.writeDefaultFiles();
    }

    public static void tick(MinecraftServer server) {
        DailyStatsManager.tick(server);
        ConfigEditing.tick(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            WellRestedEffect.tick(player);
            PlayerSleepStateSync.sync(player);
        }
    }

    @SuppressWarnings("resource")
    public static Player.BedSleepingProblem trySleep(ServerPlayer player, BlockPos bedPos) {
        int comfortLevel = ComfortCalculator.calculateComfortLevel(player, bedPos);
        if (ComfortCalculator.blocksSleep(comfortLevel) && MTEvents.sleepBlocked(player, comfortLevel)) {
            player.sendSystemMessage(Component.translatable("midnightthoughts.sleep.nightmare_blocked"), true);
            return Player.BedSleepingProblem.OTHER_PROBLEM;
        }
        SleepTracker tracker = DailyStatsManager.getSleepTracker(player.level().getServer());
        if (tracker != null) tracker.markSleepAttempt(player.getUUID(), comfortLevel);
        PlayerSleepStateSync.sync(player);
        return null;
    }

    @SuppressWarnings("resource")
    public static void onWokeUp(ServerPlayer player) {
        SleepTracker tracker = DailyStatsManager.getSleepTracker(player.level().getServer());
        if (tracker != null) tracker.markPlayerWoke(player);
    }

    public static void onLevelWakesSleepers(ServerLevel level) {
        if (level.dimension() == Level.OVERWORLD) return;
        SleepTracker tracker = DailyStatsManager.getSleepTracker(level.getServer());
        if (tracker == null) return;
        Set<UUID> sleepers = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSleeping()) sleepers.add(player.getUUID());
        }
        tracker.finishSleepOutsideOverworld(sleepers);
    }

    public static void onDeath(ServerPlayer player) {
        WellRestedEffect.clear(player);
    }

    public static void onJoin(ServerPlayer player) {
        DailyStatsManager.onPlayerJoin(player);
        MTNetwork.sendToPlayer(player, UserContentInitializer.buildPacket());
        MTNetwork.sendToPlayer(player, new SyncAchievementsPacket(AchievementLoader.load()));
        MTNetwork.sendToPlayer(player, SyncConfigPacket.of(MidnightThoughtsConfig.getInstance()));
    }

    public static void onLeave(ServerPlayer player) {
        ConfigEditing.forget(player.getUUID());
        ComfortCalculator.invalidateCache(player);
        DailyStatsManager.onPlayerLeave(player);
        PlayerSleepStateSync.clear(player.getUUID());
    }

    public static void onStopping(MinecraftServer server) {
        DailyStatsManager.onServerStop(server);
        UserContentInitializer.invalidateCache();
    }

    public static void inspectComfort(ServerPlayer player, RequestComfortPacket packet) {
        ComfortInfoPacket info = ComfortCalculator.inspect(player, packet.pos());
        if (info != null) MTNetwork.sendToPlayer(player, info);
    }

    @SuppressWarnings("resource")
    public static void sendMoonPhase(ServerPlayer player) {
        MTNetwork.sendToPlayer(player, MoonPhasePacket.current(player.level().getServer()));
    }

    public static void syncConfig(MinecraftServer server) {
        ConfigEditing.changed(server);
        ComfortCalculator.clearCache();
        MTNetwork.sendToAll(server, SyncConfigPacket.of(MidnightThoughtsConfig.getInstance()));
    }
}
