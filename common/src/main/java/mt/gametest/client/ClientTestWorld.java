package mt.gametest.client;

import mt.server.WellRestedEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.UncheckedIOException;

@SuppressWarnings("resource")
final class ClientTestWorld {
    private static final String NAME = "midnightthoughts-client-tests";
    private static final int OPEN_TIMEOUT = 1200;
    private static final int NEVER_SKIP_NIGHT = 101;
    private static final int SKIP_NIGHT = 100;
    private static final long DAY = 1000L;
    private static final long NIGHT = 18000L;
    private static final int GET_UP_TIMEOUT = 60;

    private static final BlockPos ROOM_FROM = new BlockPos(-5, 99, -5);
    private static final BlockPos ROOM_TO = new BlockPos(6, 104, 7);
    private static final BlockPos FOOT = new BlockPos(0, 100, 0);
    private static final BlockPos HEAD = FOOT.relative(Direction.SOUTH);
    private static final Vec3 STANDING_SPOT = new Vec3(2.5, 100.0, 1.0);
    private static final Vec3 BED_CENTER = new Vec3(0.5, 100.4, 1.0);

    private ClientTestWorld() {}

    static void open(ClientTestContext test) {
        Minecraft minecraft = test.minecraft;
        test.then(() -> {
            deleteOld(minecraft.getLevelSource());
            CreateWorldScreen.openFresh(minecraft, minecraft.screen);
        });
        test.waitFor("the world creation screen", OPEN_TIMEOUT, () -> {
            if (!(minecraft.screen instanceof CreateWorldScreen screen)) return false;
            WorldCreationUiState settings = screen.getUiState();
            settings.setName(NAME);
            settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            settings.setDifficulty(Difficulty.PEACEFUL);
            settings.setAllowCommands(false);
            settings.setGenerateStructures(false);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(type -> type.preset() != null && type.preset().is(WorldPresets.FLAT))
                    .findFirst().orElseThrow());
            return true;
        });
        test.press("selectWorld.create");
        test.waitFor("the player to enter the test world", OPEN_TIMEOUT,
                () -> minecraft.level != null && minecraft.player != null && minecraft.screen == null);
        test.server("build the bedroom", ClientTestWorld::build);
    }

    private static void deleteOld(LevelStorageSource saves) {
        if (!saves.levelExists(NAME)) return;
        try (LevelStorageSource.LevelStorageAccess old = saves.createAccess(NAME)) {
            old.deleteLevel();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void build(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        for (BlockPos pos : BlockPos.betweenClosed(ROOM_FROM, ROOM_TO)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        paintWalls(player, Blocks.SPRUCE_PLANKS);
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        level.setBlock(HEAD, bed.setValue(BedBlock.PART, BedPart.HEAD), Block.UPDATE_ALL);
        level.setBlock(FOOT, bed.setValue(BedBlock.PART, BedPart.FOOT), Block.UPDATE_ALL);
    }

    static void paintWalls(ServerPlayer player, Block walls) {
        ServerLevel level = player.serverLevel();
        for (BlockPos pos : BlockPos.betweenClosed(ROOM_FROM, ROOM_TO)) {
            if (isWall(pos)) level.setBlock(pos, walls.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static boolean isWall(BlockPos pos) {
        return pos.getX() == ROOM_FROM.getX() || pos.getX() == ROOM_TO.getX()
                || pos.getY() == ROOM_FROM.getY() || pos.getY() == ROOM_TO.getY()
                || pos.getZ() == ROOM_FROM.getZ() || pos.getZ() == ROOM_TO.getZ();
    }

    static void tidy(ServerPlayer player) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);
        ServerLevel level = player.serverLevel();
        GameRules rules = level.getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, player.server);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, player.server);
        rules.getRule(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE).set(NEVER_SKIP_NIGHT, player.server);
        level.setWeatherParameters(1_000_000, 0, false, false);
        level.setDayTime(DAY);
        paintWalls(player, Blocks.SPRUCE_PLANKS);
        WellRestedEffect.clear(player);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        player.teleportTo(level, STANDING_SPOT.x, STANDING_SPOT.y, STANDING_SPOT.z, 90.0F, 20.0F);
    }

    static void lookAtBed(ClientTestContext test) {
        test.player().lookAt(EntityAnchorArgument.Anchor.EYES, BED_CENTER);
    }

    static void fallAsleep(ClientTestContext test, boolean skipNight) {
        test.server("make it night", player -> {
            ServerLevel level = player.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(skipNight, player.server);
            level.getGameRules().getRule(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE)
                    .set(skipNight ? SKIP_NIGHT : NEVER_SKIP_NIGHT, player.server);
            level.setDayTime(NIGHT);
        });
        test.idle(5);
        test.server("lie down", player -> player.startSleepInBed(HEAD).ifLeft(problem -> {
            throw new AssertionError("the player could not lie down: " + problem);
        }));
        test.waitFor("the player to fall asleep", GET_UP_TIMEOUT, () -> test.player().isSleeping());
    }

    static void getUp(ClientTestContext test) {
        test.server("get up", player -> player.stopSleepInBed(false, true));
        test.waitFor("the player to get up", GET_UP_TIMEOUT, () -> !test.player().isSleeping());
    }
}
