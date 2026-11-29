package mt.server;

import mt.MTConstants;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ComfortInfoPacket;
import mt.platform.MTEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ComfortCalculator {
    private static final MidnightThoughtsConfig CONFIG = MidnightThoughtsConfig.getInstance();
    private static final int RECALCULATE_INTERVAL = 100;
    private static final int MAX_SCAN_RADIUS = 8;

    private static final TagKey<Block> LIGHTING_TAG = tag("comfort_lighting");
    private static final TagKey<Block> CARPET_TAG = tag("comfort_carpet");
    private static final TagKey<Block> FURNITURE_TAG = tag("comfort_furniture");
    private static final TagKey<Block> DECOR_TAG = tag("comfort_decoration");
    private static final TagKey<Block> STRUCTURE_TAG = tag("comfort_structure");
    private static final TagKey<Block> NEGATIVE_MACABRE_TAG = tag("comfort_negative_macabre");
    private static final TagKey<Block> NEGATIVE_HOSTILE_TAG = tag("comfort_negative_hostile");
    private static final TagKey<Block> NEGATIVE_DARK_TAG = tag("comfort_negative_dark");

    @SuppressWarnings("unchecked")
    private static final TagKey<Block>[] ALL_TAGS = (TagKey<Block>[]) new TagKey[]{
            LIGHTING_TAG, CARPET_TAG, FURNITURE_TAG, DECOR_TAG, STRUCTURE_TAG,
            NEGATIVE_MACABRE_TAG, NEGATIVE_HOSTILE_TAG, NEGATIVE_DARK_TAG
    };

    public static final String[] CATEGORY_NAMES = {
            "lighting", "carpet", "furniture", "decoration", "structure", "macabre", "hostile", "dark"
    };

    private static final int INSPECT_INTERVAL = 5;
    private static final double INSPECT_RANGE_SQR = 64.0;

    private record CachedComfort(int comfortLevel, long calculatedAtTick, BlockPos pos) {}
    private static final Map<UUID, CachedComfort> cache = new HashMap<>();
    private record Inspection(long tick, ComfortInfoPacket packet) {}
    private static final Map<UUID, Inspection> inspected = new HashMap<>();

    public record ComfortDebug(boolean enabled, int scanRadius, boolean[] found, int[] weights, int total,
                               int nightmareThreshold, int sleepBlockThreshold,
                               boolean nightmareEnabled, boolean sleepBlockEnabled,
                               boolean nightmare, boolean sleepBlocked) {}

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, MTConstants.id(name));
    }

    private static int[] currentWeights() {
        MidnightThoughtsConfig.ComfortWeights w = CONFIG.getComfort().weights;
        return new int[]{ w.lighting, w.carpet, w.furniture, w.decoration, w.structure, w.macabre, w.hostile, w.dark };
    }

    public static BlockPos defaultOrigin(ServerPlayer player) {
        return player.getSleepingPos().orElse(player.blockPosition());
    }

    @SuppressWarnings("resource")
    private static boolean[] scanFound(ServerPlayer player, BlockPos origin) {
        int scanRadius = Mth.clamp(CONFIG.getComfort().scanRadius, 0, MAX_SCAN_RADIUS);
        Level world = player.level();

        boolean[] found = new boolean[ALL_TAGS.length];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        outer:
        for (int x = -scanRadius; x <= scanRadius; x++) {
            for (int y = -scanRadius; y <= scanRadius; y++) {
                for (int z = -scanRadius; z <= scanRadius; z++) {
                    cursor.setWithOffset(origin, x, y, z);
                    BlockState state = world.getBlockState(cursor);
                    boolean allFound = true;
                    for (int i = 0; i < ALL_TAGS.length; i++) {
                        if (!found[i] && state.is(ALL_TAGS[i])) found[i] = true;
                        if (!found[i]) allFound = false;
                    }
                    if (allFound) break outer;
                }
            }
        }
        return found;
    }

    public static int calculateComfortLevel(ServerPlayer player) {
        return calculateComfortLevel(player, defaultOrigin(player));
    }

    @SuppressWarnings("resource")
    public static int calculateComfortLevel(ServerPlayer player, BlockPos origin) {
        if (!CONFIG.getComfort().enabled) {
            return 0;
        }

        long currentTick = player.level().getGameTime();
        UUID uuid = player.getUUID();

        CachedComfort cached = cache.get(uuid);
        if (cached != null
                && (currentTick - cached.calculatedAtTick()) < RECALCULATE_INTERVAL
                && cached.pos().equals(origin)) {
            return cached.comfortLevel();
        }

        int comfortLevel = sum(scanFound(player, origin), currentWeights());
        cache.put(uuid, new CachedComfort(comfortLevel, currentTick, origin));

        comfortLevel = MTEvents.comfortCalculated(player, comfortLevel);

        cache.put(uuid, new CachedComfort(comfortLevel, currentTick, origin));
        return comfortLevel;
    }

    public static ComfortDebug debug(ServerPlayer player) {
        MidnightThoughtsConfig.ComfortSettings c = CONFIG.getComfort();
        int scanRadius = Mth.clamp(c.scanRadius, 0, MAX_SCAN_RADIUS);
        int[] weights = currentWeights();
        boolean[] found = c.enabled ? scanFound(player, defaultOrigin(player)) : new boolean[ALL_TAGS.length];
        int total = c.enabled ? sum(found, weights) : 0;
        return new ComfortDebug(c.enabled, scanRadius, found, weights, total,
                c.nightmareThreshold, c.sleepBlockThreshold, c.nightmareEnabled, c.sleepBlockEnabled,
                isNightmare(total), blocksSleep(total));
    }

    public static BlockPos bedOrigin(BlockState state, BlockPos pos) {
        if (!(state.getBlock() instanceof BedBlock) && !state.is(BlockTags.BEDS)) return null;
        if (!state.hasProperty(BedBlock.PART) || !state.hasProperty(BedBlock.FACING)) return pos;
        return state.getValue(BedBlock.PART) == BedPart.HEAD ? pos : pos.relative(state.getValue(BedBlock.FACING));
    }

    @SuppressWarnings("resource")
    public static ComfortInfoPacket inspect(ServerPlayer player, BlockPos target) {
        if (!CONFIG.getComfort().enabled) return null;
        Level world = player.level();
        if (!world.isLoaded(target) || player.distanceToSqr(Vec3.atCenterOf(target)) > INSPECT_RANGE_SQR) return null;
        BlockPos head = bedOrigin(world.getBlockState(target), target);
        if (head == null) return null;
        long tick = world.getGameTime();
        Inspection last = inspected.get(player.getUUID());
        if (last != null && tick - last.tick() < INSPECT_INTERVAL) {
            return last.packet().pos().equals(target) ? last.packet() : null;
        }
        boolean[] found = scanFound(player, head);
        int[] weights = currentWeights();
        int total = sum(found, weights);
        int mask = 0;
        List<Integer> shown = new ArrayList<>(weights.length);
        for (int i = 0; i < found.length; i++) {
            if (found[i]) mask |= 1 << i;
            shown.add(weights[i]);
        }
        ComfortInfoPacket packet = new ComfortInfoPacket(target, total, mask, List.copyOf(shown), isNightmare(total),
                blocksSleep(total));
        inspected.put(player.getUUID(), new Inspection(tick, packet));
        return packet;
    }

    private static int sum(boolean[] found, int[] weights) {
        int total = 0;
        for (int i = 0; i < found.length; i++) {
            if (found[i]) total += weights[i];
        }
        return total;
    }

    public static boolean isNightmare(int comfortLevel) {
        MidnightThoughtsConfig.ComfortSettings c = CONFIG.getComfort();
        return c.enabled && c.nightmareEnabled && comfortLevel <= c.nightmareThreshold;
    }

    public static boolean blocksSleep(int comfortLevel) {
        MidnightThoughtsConfig.ComfortSettings c = CONFIG.getComfort();
        return c.enabled && c.sleepBlockEnabled && comfortLevel <= c.sleepBlockThreshold;
    }

    public static void invalidateCache(ServerPlayer player) {
        cache.remove(player.getUUID());
        inspected.remove(player.getUUID());
    }

    public static void clearCache() {
        cache.clear();
        inspected.clear();
    }
}
