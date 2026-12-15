package mt.server;

import mt.config.MidnightThoughtsConfig;
import mt.platform.MTEvents;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

public class WellRestedEffect {
    private static final MidnightThoughtsConfig CONFIG = MidnightThoughtsConfig.getInstance();

    public static final int MAX_LEVEL = 5;
    static final int PHASES = 3;
    private static final int REGEN_INTERVAL_TICKS = 100;

    public static int levelFor(int comfortLevel, boolean mvp) {
        if (!CONFIG.getWellRested().enabled) return 0;
        if (mvp) return MAX_LEVEL;
        return Mth.clamp(comfortLevel, 0, MAX_LEVEL);
    }

    public static void applyToPlayer(ServerPlayer player, int comfortLevel) {
        if (comfortLevel <= 0) return;
        int level = Math.min(comfortLevel, MAX_LEVEL);
        start(player, level, durationTicks(level), false);
    }

    public static void applyMvpToPlayer(ServerPlayer player) {
        start(player, MAX_LEVEL, mvpDurationTicks(), true);
    }

    private static void start(ServerPlayer player, int level, int durationTicks, boolean mvp) {
        if (!CONFIG.getWellRested().enabled) return;
        remove(player);

        WellRestedState.of(player).start(level, durationTicks, mvp);

        WellRestedBuffs.apply(player, CONFIG.getWellRested().getLevel(level), 0, durationTicks, durationTicks);
        player.setHealth(player.getMaxHealth());
        MTEvents.wellRestedApplied(player, level, mvp, durationTicks);
    }

    public static void clear(ServerPlayer player) {
        boolean had = hasEffect(player);
        remove(player);
        syncAttributes(player);
        if (had) MTEvents.wellRestedExpired(player);
    }

    public static void tick(ServerPlayer player) {
        if (isClear(player)) return;

        int totalTicks = getTotalDurationTicksForPlayer(player);
        int ticksRemaining = Math.min(getTicksRemaining(player), totalTicks);
        if (!CONFIG.getWellRested().enabled || ticksRemaining <= 0) {
            expire(player);
            return;
        }

        ticksRemaining--;
        WellRestedState state = WellRestedState.of(player);
        state.setTicksRemaining(ticksRemaining);

        MidnightThoughtsConfig.WellRestedLevel level = CONFIG.getWellRested().getLevel(getLevel(player));
        int phaseTicks = totalTicks / PHASES;
        int phase = phaseTicks > 0 ? Math.min((totalTicks - ticksRemaining) / phaseTicks, PHASES - 1) : 0;

        boolean reattach = state.takeReattach();
        if (state.phase() != phase) {
            state.setPhase(phase);
            WellRestedBuffs.apply(player, level, phase, ticksRemaining, totalTicks);
            settle(player, state);
        } else if (reattach) {
            WellRestedBuffs.reattach(player, level, phase);
            settle(player, state);
        }

        if (level.regenBonus > 0 && ticksRemaining % REGEN_INTERVAL_TICKS == 0) {
            float maxHealth = player.getMaxHealth();
            if (player.getHealth() < maxHealth) {
                player.setHealth(Math.min(player.getHealth() + maxHealth * level.regenBonus * 0.5f, maxHealth));
            }
        }
    }

    private static void settle(ServerPlayer player, WellRestedState state) {
        syncAttributes(player);
        float health = state.takeHealthToRestore();
        if (health > 0) player.setHealth(Math.min(health, player.getMaxHealth()));
    }

    private static void expire(ServerPlayer player) {
        remove(player);
        syncAttributes(player);
        MTEvents.wellRestedExpired(player);
    }

    private static void remove(ServerPlayer player) {
        WellRestedState.of(player).stop();
        WellRestedBuffs.removeAll(player);
    }

    private static void syncAttributes(ServerPlayer player) {
        var dirty = player.getAttributes().getDirtyAttributes();
        if (!dirty.isEmpty()) {
            player.connection.send(new ClientboundUpdateAttributesPacket(player.getId(), dirty));
            dirty.clear();
        }
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
    }

    private static int durationTicks(int level) {
        return minutesToTicks(CONFIG.getWellRested().getLevel(level).durationMinutes);
    }

    private static int mvpDurationTicks() {
        return minutesToTicks(CONFIG.getMvp().mvpWellRestedDurationMinutes);
    }

    private static int minutesToTicks(int minutes) {
        return minutes * 60 * 20;
    }

    public static int getTotalDurationTicksForPlayer(ServerPlayer player) {
        return isMvp(player) ? mvpDurationTicks() : durationTicks(Mth.clamp(getLevel(player), 1, MAX_LEVEL));
    }

    public static boolean isClear(ServerPlayer player) {
        return !WellRestedState.of(player).running();
    }

    public static boolean hasEffect(ServerPlayer player) {
        return getTicksRemaining(player) > 0;
    }

    public static boolean isMvp(ServerPlayer player) {
        return WellRestedState.of(player).mvp();
    }

    public static int getTicksRemaining(ServerPlayer player) {
        return WellRestedState.of(player).ticksRemaining();
    }

    public static int getLevel(ServerPlayer player) {
        return WellRestedState.of(player).level();
    }

    public static int getCurrentPhase(ServerPlayer player) {
        return Math.max(0, WellRestedState.of(player).phase());
    }
}
