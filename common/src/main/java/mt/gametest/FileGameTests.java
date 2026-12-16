package mt.gametest;

import mt.config.MidnightThoughtsConfig;
import mt.gametest.TestContext.Bed;
import mt.network.packet.SyncConfigPacket;
import mt.server.StatsStorage;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.UUID;

@SuppressWarnings("resource")
final class FileGameTests {

    private static final String ID = "files";

    private FileGameTests() {}

    static Path configFile() {
        return MidnightThoughtsConfig.getConfigDir().resolve("midnightthoughts.json");
    }

    static void write(Path path, String text) {
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, text, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static void setModified(Path path, FileTime time) {
        try {
            Files.setLastModifiedTime(path, time);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static FileTime modified(Path path) {
        try {
            return Files.getLastModifiedTime(path);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static void delete(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "Files", List.of(
                "a deleted config is recreated with defaults by /midnightthoughts reload config",
                "an edited config is applied on reload and sent to every player",
                "a broken config is backed up and replaced, /midnightthoughts config recreate keeps a backup",
                "the per player stats file survives relogging and a broken stats file is backed up",
                "huge, negative or broken numbers in the stats file are clamped to safe values",
                "reloading an unchanged config leaves the file alone, a config missing a section is completed on disk")));

        cases.add(new GameTestCase(ID, "deleted_config_recreated", "A deleted config is recreated with defaults on reload", 100, ctx -> {
            MockPlayer player = ctx.join("Admin");
            ctx.then(() -> {
                delete(configFile());
                ctx.check(ctx.op("midnightthoughts reload config").result() > 0, "the reload command failed");
                ctx.check(Files.exists(configFile()), "the config file was not recreated");
                ctx.equal(5, ctx.config().getComfort().scanRadius, "scan radius after recreating");
                ctx.check(!ctx.sent(player, SyncConfigPacket.class).isEmpty(), "the config was not sent to the player");
            });
        }));

        cases.add(new GameTestCase(ID, "edited_config_applied", "An edited config is applied on reload and sent to players", 100, ctx -> {
            MockPlayer player = ctx.join("Admin");
            ctx.then(() -> {
                write(configFile(), "{\"comfort\":{\"scanRadius\":3},\"ui\":{\"theme\":\"magic\"}}");
                ctx.check(ctx.op("midnightthoughts reload config").result() > 0, "the reload command failed");
                ctx.equal(3, ctx.config().getComfort().scanRadius, "scan radius after the edit");
                ctx.equal("magic", ctx.lastSent(player, SyncConfigPacket.class).theme(), "theme sent to the player");
            });
        }));

        cases.add(new GameTestCase(ID, "broken_config_backed_up", "A broken config is backed up and replaced with defaults", 100, ctx -> {
            ctx.join("Admin");
            ctx.then(() -> {
                Path broken = configFile().resolveSibling("midnightthoughts.json.broken");
                delete(broken);
                write(configFile(), "{ this is not json");
                ctx.check(ctx.op("midnightthoughts reload config").result() > 0, "the reload command failed");
                ctx.check(Files.exists(broken), "the broken config was not kept");
                ctx.equal("{ this is not json", read(broken), "content of the kept broken config");
                ctx.equal(5, ctx.config().getComfort().scanRadius, "scan radius after the broken config");
            });
        }));

        cases.add(new GameTestCase(ID, "recreate_keeps_a_backup", "/midnightthoughts config recreate keeps a backup", 100, ctx -> {
            MockPlayer player = ctx.join("Admin");
            ctx.then(() -> {
                write(configFile(), "{\"comfort\":{\"scanRadius\":7}}");
                ctx.op("midnightthoughts reload config");
                ctx.equal(7, ctx.config().getComfort().scanRadius, "scan radius before recreating");
                int synced = ctx.sent(player, SyncConfigPacket.class).size();
                TestContext.CommandResult result = ctx.op("midnightthoughts config recreate");
                ctx.check(result.result() > 0, "the recreate command failed");
                Path backup = configFile().resolveSibling("midnightthoughts.json.backup");
                ctx.check(Files.exists(backup), "no backup was made");
                ctx.check(read(backup).contains("\"scanRadius\": 7"), "the backup does not hold the old config");
                ctx.equal(5, ctx.config().getComfort().scanRadius, "scan radius after recreating");
                ctx.check(ctx.sent(player, SyncConfigPacket.class).size() > synced, "the new config was not sent");
            });
        }));

        cases.add(new GameTestCase(ID, "stats_survive_relogging", "Stats since the last sleep survive relogging", 1200, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer[] player = {ctx.joinAt("Returning", bed)};
            player[0].get().awardStat(Stats.JUMP, 20);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player[0], bed))
                    .sleepThroughTheNight("the first night", player[0])
                    .then(() -> {
                        ctx.equal(20, ctx.summaryLine(ctx.lastSummary(player[0]), player[0]).jumps(), "jumps on the first night");
                        player[0].get().awardStat(Stats.JUMP, 5);
                        player[0] = ctx.rejoin(player[0], bed.standingSpot());
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player[0], bed))
                    .sleepThroughTheNight("the second night", player[0])
                    .then(() -> ctx.equal(5, ctx.summaryLine(ctx.lastSummary(player[0]), player[0]).jumps(), "jumps after relogging"));
        }));

        cases.add(new GameTestCase(ID, "broken_stats_file", "A broken stats file is backed up and sleeping still works", 700, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Sleeper", bed);
            Path stats = ctx.server().getWorldPath(LevelResource.ROOT).resolve("midnightthoughts_stats.json");
            Path broken = stats.resolveSibling("midnightthoughts_stats.json.broken");
            ctx.then(() -> {
                StatsStorage.unload();
                delete(broken);
                write(stats, "[[[ not stats");
                ctx.night();
            }).idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> {
                        SleepGameTests.expectSummary(ctx, player, 1);
                        ctx.check(Files.exists(broken), "the broken stats file was not kept");
                        ctx.equal("[[[ not stats", read(broken), "content of the kept broken stats file");
                    });
        }));

        cases.add(new GameTestCase(ID, "odd_stats_values", "Odd numbers in the stats file are clamped instead of breaking anything", 100, ctx -> {
            Path stats = ctx.server().getWorldPath(LevelResource.ROOT).resolve("midnightthoughts_stats.json");
            UUID id = UUID.fromString("00000000-0000-0000-0000-00000000abcd");
            ctx.then(() -> {
                StatsStorage.unload();
                String before = Files.exists(stats) ? read(stats) : null;
                write(stats, "{\"" + id + "\":{\"baseJumps\":99999999999,\"recordDistance\":-5,"
                        + "\"baseDeaths\":\"seven\",\"recordMobs\":[1],\"baseMobsKilled\":12}}");
                StatsStorage.SavedPlayerStats saved = ctx.notNull(StatsStorage.loadPlayerStats(ctx.server(), id), "the stored player");
                ctx.equal(List.of(Integer.MAX_VALUE / 2, 0, 0, 0, 12, 0),
                        List.of(saved.baseJumps, saved.recordDistance, saved.baseDeaths, saved.recordMobs,
                                saved.baseMobsKilled, saved.totalSleeps),
                        "values read from the file");
                StatsStorage.unload();
                if (before == null) delete(stats);
                else write(stats, before);
            });
        }));

        cases.add(new GameTestCase(ID, "unchanged_config_not_rewritten", "Reloading an unchanged config does not write the file", 100, ctx -> {
            ctx.join("Admin");
            ctx.then(() -> {
                ctx.equal(1, ctx.op("midnightthoughts reload config").result(), "result of the first reload");
                FileTime old = FileTime.fromMillis(1_000_000L);
                setModified(configFile(), old);
                ctx.equal(1, ctx.op("midnightthoughts reload config").result(), "result of the second reload");
                ctx.equal(old, modified(configFile()), "time of the config file");
            });
        }));

        cases.add(new GameTestCase(ID, "missing_section_completed", "A config missing a section is completed on disk", 100, ctx -> {
            ctx.join("Admin");
            ctx.then(() -> {
                write(configFile(), "{\"comfort\":{\"scanRadius\":4}}");
                ctx.equal(1, ctx.op("midnightthoughts reload config").result(), "result of the reload");
                String stored = read(configFile());
                ctx.check(stored.contains("\"sleepOverlay\""), "the missing overlay section was not written");
                ctx.equal(4, ctx.config().getComfort().scanRadius, "scan radius kept from the file");
            });
        }));
    }
}
