package mt.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Either;
import mt.MTConstants;
import mt.config.MidnightThoughtsConfig;
import mt.network.MTPacket;
import mt.network.packet.DailySummaryPacket;
import mt.server.ComfortCalculator;
import mt.server.DailyStatsManager;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

@SuppressWarnings("resource")
public final class TestContext {

    public enum Decor {
        LIGHTING(Blocks.GLOWSTONE),
        CARPET(Blocks.WHITE_CARPET),
        FURNITURE(Blocks.BOOKSHELF),
        DECORATION(Blocks.FLOWER_POT),
        STRUCTURE(Blocks.GLASS),
        MACABRE(Blocks.SKELETON_SKULL),
        HOSTILE(Blocks.NETHERRACK),
        DARK(Blocks.OBSIDIAN);

        private final Block block;

        Decor(Block block) {
            this.block = block;
        }

        public Block block() {
            return block;
        }
    }

    public record Bed(BlockPos foot, BlockPos head) {
        public BlockPos standingSpot() {
            return foot.east();
        }
    }

    public record CommandResult(int result, List<String> output) {
        public boolean mentions(String text) {
            for (String line : output) {
                if (line.contains(text)) return true;
            }
            return false;
        }
    }

    private interface Step {
        boolean tick(long now);
    }

    private static final int[][] DECOR_SLOTS = {
            {-2, -1}, {-2, 0}, {-2, 1}, {-1, 2}, {0, 2}, {1, 2}, {2, 1}, {2, 2}
    };

    private static final int ARENA_WIDTH = 21;
    private static final int ARENA_HEIGHT = 8;
    private static final int TERRAIN_MARGIN = 8;
    private static final List<TagKey<Block>> COMFORT_TAGS = Stream.of(
            "comfort_lighting", "comfort_carpet", "comfort_furniture", "comfort_decoration",
            "comfort_structure", "comfort_negative_macabre", "comfort_negative_hostile", "comfort_negative_dark")
            .map(name -> TagKey.create(Registries.BLOCK, MTConstants.id(name)))
            .toList();

    private final GameTestHelper helper;
    private final List<MockPlayer> players = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private int stepIndex;
    private boolean finished;
    private long lastTick;

    TestContext(GameTestHelper helper) {
        this.helper = helper;
    }

    public ServerLevel level() {
        return helper.getLevel();
    }

    public MinecraftServer server() {
        return level().getServer();
    }

    public MidnightThoughtsConfig config() {
        return MidnightThoughtsConfig.getInstance();
    }

    List<MockPlayer> players() {
        return players;
    }

    public BlockPos at(int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

    void prepareArena() {
        ServerLevel level = level();
        for (int x = -TERRAIN_MARGIN; x < ARENA_WIDTH + TERRAIN_MARGIN; x++) {
            for (int z = -TERRAIN_MARGIN; z < ARENA_WIDTH + TERRAIN_MARGIN; z++) {
                for (int y = -TERRAIN_MARGIN; y < ARENA_HEIGHT + TERRAIN_MARGIN; y++) {
                    boolean inArena = x >= 0 && x < ARENA_WIDTH && z >= 0 && z < ARENA_WIDTH
                            && y >= 0 && y < ARENA_HEIGHT;
                    BlockPos pos = at(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (inArena) {
                        if (state.getBlock() instanceof FallingBlock) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                        continue;
                    }
                    if (COMFORT_TAGS.stream().noneMatch(state::is)) continue;
                    Block replacement = y < 0 || state.getBlock() instanceof FallingBlock ? Blocks.STONE : Blocks.AIR;
                    level.setBlock(pos, replacement.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                stabilizeColumn(level, at(x, ARENA_HEIGHT, z));
            }
        }
        enclose(level);
        BlockPos corner = at(ARENA_WIDTH + TERRAIN_MARGIN, 0, ARENA_WIDTH + TERRAIN_MARGIN);
        AABB area = AABB.encapsulatingFullBlocks(at(-TERRAIN_MARGIN, -TERRAIN_MARGIN, -TERRAIN_MARGIN),
                new BlockPos(corner.getX(), level.getMaxY(), corner.getZ()));
        level.getEntities((Entity) null, area, entity -> !(entity instanceof Player)).forEach(Entity::discard);
    }

    private void enclose(ServerLevel level) {
        BlockState shell = Blocks.BARRIER.defaultBlockState();
        for (int x = -1; x <= ARENA_WIDTH; x++) {
            for (int z = -1; z <= ARENA_WIDTH; z++) {
                boolean wall = x < 0 || x == ARENA_WIDTH || z < 0 || z == ARENA_WIDTH;
                for (int y = wall ? -1 : ARENA_HEIGHT; y <= ARENA_HEIGHT; y++) {
                    level.setBlock(at(x, y, z), shell, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void stabilizeColumn(ServerLevel level, BlockPos bottom) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bottom.getX(), bottom.getZ());
        BlockPos.MutableBlockPos pos = bottom.mutable();
        for (int y = bottom.getY(); y < top; y++) {
            pos.setY(y);
            if (level.getBlockState(pos).getBlock() instanceof FallingBlock) {
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    public String comfortBreakdown(Bed bed) {
        int radius = Math.clamp(config().getComfort().scanRadius, 0, 8);
        BlockPos origin = at(0, 0, 0);
        StringBuilder found = new StringBuilder();
        for (TagKey<Block> tag : COMFORT_TAGS) {
            BlockPos hit = firstInRadius(bed.head(), radius, tag);
            if (hit == null) continue;
            BlockPos relative = hit.subtract(origin);
            if (!found.isEmpty()) found.append(", ");
            found.append(tag.location().getPath()).append(' ')
                    .append(level().getBlockState(hit).getBlock().getDescriptionId())
                    .append(" at ").append(relative.getX()).append(' ')
                    .append(relative.getY()).append(' ').append(relative.getZ());
        }
        return found.isEmpty() ? "nothing" : found.toString();
    }

    private BlockPos firstInRadius(BlockPos center, int radius, TagKey<Block> tag) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius),
                center.offset(radius, radius, radius))) {
            if (level().getBlockState(pos).is(tag)) return pos.immutable();
        }
        return null;
    }

    public void place(BlockPos absolute, Block block) {
        level().setBlock(absolute, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    public void clear(BlockPos absolute) {
        level().setBlock(absolute, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    public Bed bed(int x, int z) {
        BlockPos foot = at(x, 1, z);
        BlockPos head = foot.relative(Direction.SOUTH);
        BlockState base = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        level().setBlock(head, base.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_ALL);
        level().setBlock(foot, base.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
        return new Bed(foot, head);
    }

    public void decorate(Bed bed, int slot, Decor decor) {
        int[] offset = DECOR_SLOTS[slot];
        place(bed.head().offset(offset[0], 0, offset[1]), decor.block());
    }

    public void decorate(Bed bed, Decor... decor) {
        for (int i = 0; i < decor.length; i++) {
            decorate(bed, i, decor[i]);
        }
    }

    public void undecorate(Bed bed) {
        for (int[] slot : DECOR_SLOTS) {
            clear(bed.head().offset(slot[0], 0, slot[1]));
        }
    }

    public MockPlayer join(String name) {
        return join(name, at(10, 1, 4), GameType.SURVIVAL);
    }

    public MockPlayer joinAt(String name, Bed bed) {
        return join(name, bed.standingSpot(), GameType.SURVIVAL);
    }

    public void joinAs(String name, GameType gameType) {
        join(name, at(10, 1, 4), gameType);
    }

    private MockPlayer join(String name, BlockPos standAt, GameType gameType) {
        MockPlayer player = MockPlayer.create(name, gameType);
        player.connect(server(), level(), standAt);
        players.add(player);
        return player;
    }

    public MockPlayer rejoin(MockPlayer previous, BlockPos standAt) {
        previous.leave();
        MockPlayer player = previous.sameProfile();
        player.connect(server(), level(), standAt);
        players.add(player);
        return player;
    }

    public void walkTo(MockPlayer player, Bed bed) {
        player.moveTo(level(), bed.standingSpot());
    }

    public Either<Player.BedSleepingProblem, Unit> sleep(MockPlayer player, Bed bed) {
        if (player.get().level() == level()) {
            walkTo(player, bed);
        }
        return player.get().startSleepInBed(bed.head());
    }

    public void sleepOrFail(MockPlayer player, Bed bed) {
        Either<Player.BedSleepingProblem, Unit> result = sleep(player, bed);
        result.ifLeft(problem -> fail(player.name() + " could not lie down: " + problem));
    }

    public void getUp(MockPlayer player) {
        player.get().stopSleepInBed(false, true);
    }

    public int comfortAt(MockPlayer player, Bed bed) {
        ComfortCalculator.invalidateCache(player.get());
        return ComfortCalculator.calculateComfortLevel(player.get(), bed.head());
    }

    public Integer sessionComfort(MockPlayer player) {
        return DailyStatsManager.sessionComfort(player.get());
    }

    public long clockTime() {
        return level().getOverworldClockTime();
    }

    public void setClockTime(long ticks) {
        server().clockManager().setTotalTicks(level().registryAccess().getOrThrow(WorldClocks.OVERWORLD), ticks);
        level().updateSkyBrightness();
    }

    public boolean isDay() {
        return level().isBrightOutside();
    }

    public long dayStart() {
        long time = clockTime();
        return time - Math.floorMod(time, 24000L);
    }

    public void setTime(long timeOfDay) {
        setClockTime(dayStart() + timeOfDay);
    }

    public void night() {
        setTime(18000L);
    }

    public void day() {
        setTime(1000L);
    }

    public void noonThunderstorm() {
        setTime(6000L);
        server().setWeatherParameters(0, 1_000_000, true, true);
        level().setRainLevel(1.0F);
        level().setThunderLevel(1.0F);
        level().updateSkyBrightness();
    }

    public void clearWeather() {
        server().setWeatherParameters(1_000_000, 0, false, false);
        level().setRainLevel(0.0F);
        level().setThunderLevel(0.0F);
        level().updateSkyBrightness();
    }

    public void daylightCycle(boolean enabled) {
        level().getGameRules().set(GameRules.ADVANCE_TIME, enabled, server());
    }

    public void weatherCycle(boolean enabled) {
        level().getGameRules().set(GameRules.ADVANCE_WEATHER, enabled, server());
    }

    public void sleepingPercentage(int percent) {
        level().getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, percent, server());
    }

    public ServerLevel nether() {
        return Objects.requireNonNull(server().getLevel(Level.NETHER), "the nether is not loaded");
    }

    public CommandResult op(String command) {
        return command(command, LevelBasedPermissionSet.OWNER, null);
    }

    public CommandResult opAs(MockPlayer player, String command) {
        return command(command, LevelBasedPermissionSet.OWNER, player.get());
    }

    public CommandResult asPlayer(MockPlayer player, String command) {
        return command(command, PermissionSet.NO_PERMISSIONS, player.get());
    }

    private CommandResult command(String command, PermissionSet permission, ServerPlayer entity) {
        List<String> output = new ArrayList<>();
        CommandSource sink = new CommandSource() {
            @Override
            public void sendSystemMessage(Component component) {
                output.add(component.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = new CommandSourceStack(sink, Vec3.atCenterOf(at(10, 1, 10)), Vec2.ZERO, level(),
                permission, "GameTest", Component.literal("GameTest"), server(), entity);
        try {
            int result = server().getCommands().getDispatcher().execute(command, source);
            return new CommandResult(result, output);
        } catch (CommandSyntaxException exception) {
            output.add(exception.getMessage());
            return new CommandResult(-1, output);
        }
    }

    public <T extends MTPacket> List<T> sent(MockPlayer player, Class<T> type) {
        return PacketLog.sentTo(player.uuid(), type);
    }

    public <T extends MTPacket> T lastSent(MockPlayer player, Class<T> type) {
        List<T> sent = sent(player, type);
        if (sent.isEmpty()) fail(player.name() + " never received " + type.getSimpleName());
        return sent.getLast();
    }

    public List<DailySummaryPacket> summaries(MockPlayer player) {
        return sent(player, DailySummaryPacket.class);
    }

    public DailySummaryPacket lastSummary(MockPlayer player) {
        return lastSent(player, DailySummaryPacket.class);
    }

    public DailySummaryPacket.PlayerDailySummary summaryLine(DailySummaryPacket packet, MockPlayer player) {
        return packet.summaries().stream()
                .filter(line -> line.playerName().equals(player.name()))
                .findFirst()
                .orElseThrow(() -> new GameTestAssertException(Component.literal("the summary has no line for " + player.name()), (int) helper.getTick()));
    }

    public void check(boolean condition, String message) {
        if (!condition) fail(message);
    }

    public void equal(Object expected, Object actual, String what) {
        if (!Objects.equals(expected, actual)) {
            fail(what + ": expected " + expected + ", got " + actual);
        }
    }

    public void near(double expected, double actual, String what) {
        if (Double.isNaN(actual) || Math.abs(expected - actual) > 1.0E-4) {
            fail(what + ": expected " + expected + ", got " + actual);
        }
    }

    public void within(int expected, int actual, int tolerance, String what) {
        if (Math.abs(expected - actual) > tolerance) {
            fail(what + ": expected " + expected + " give or take " + tolerance + ", got " + actual);
        }
    }

    public void fail(String message) {
        throw new GameTestAssertException(Component.literal(message), (int) helper.getTick());
    }

    public <T> T notNull(T value, String what) {
        if (value == null) fail(what + " is missing");
        return value;
    }

    public TestContext then(Runnable action) {
        steps.add(_ -> {
            action.run();
            return true;
        });
        return this;
    }

    public TestContext idle(int ticks) {
        steps.add(new Step() {
            private long until = -1L;

            @Override
            public boolean tick(long now) {
                if (until < 0L) until = now + ticks;
                return now >= until;
            }
        });
        return this;
    }

    public TestContext waitFor(String what, int maxTicks, BooleanSupplier condition) {
        steps.add(new Step() {
            private long deadline = -1L;

            @Override
            public boolean tick(long now) {
                if (deadline < 0L) deadline = now + maxTicks;
                if (condition.getAsBoolean()) return true;
                if (now >= deadline) fail("gave up waiting for " + what + " after " + maxTicks + " ticks");
                return false;
            }
        });
        return this;
    }

    public TestContext sleepThroughTheNight(String what, MockPlayer sleeper) {
        return waitFor(what, 400, () -> isDay() && !sleeper.get().isSleeping()).idle(3);
    }

    void start() {
        helper.failIfEver(this::tick);
    }

    long lastTick() {
        return lastTick;
    }

    private void tick() {
        if (finished) return;
        lastTick = helper.getTick();
        for (MockPlayer player : List.copyOf(players)) {
            player.tick();
        }
        long now = helper.getTick();
        while (stepIndex < steps.size()) {
            if (!steps.get(stepIndex).tick(now)) return;
            stepIndex++;
        }
        finished = true;
        helper.succeed();
    }
}
