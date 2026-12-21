package mt.gametest;

import mt.config.MidnightThoughtsConfig;
import mt.gametest.TestContext.Bed;
import mt.network.packet.DailySummaryPacket;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.SleepingPlayersPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.network.packet.UserContentPacket;
import mt.server.ComfortCalculator;
import mt.server.DailyStatsManager;
import mt.server.StatsStorage;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@SuppressWarnings("resource")
final class CostGameTests {

    private static final String ID = "cost";
    private static final FileTime OLD = FileTime.fromMillis(1_000_000L);
    private static final long SCAN_BUDGET_MS = 500;
    private static final long NIGHT_BUDGET_MS = 250;

    private CostGameTests() {}

    private static FileTime touchOld(Path file) {
        try {
            if (!Files.exists(file)) return null;
            Files.setLastModifiedTime(file, OLD);
            return Files.getLastModifiedTime(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static FileTime modified(Path file) {
        try {
            return Files.exists(file) ? Files.getLastModifiedTime(file) : null;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "Cost under load", List.of(
                "fifty players at the largest scan radius are measured in well under the time of a tick each",
                "the summary for fifty sleepers is built in time and every sleeper gets exactly one",
                "a cached comfort value is reused instead of scanning the room again",
                "the sleeping players HUD and the sleep state are sent only when they change",
                "joining sends the config, achievements and custom slides once, a reload sends every player exactly one new config",
                "nothing is written to disk while players are simply online")));

        cases.add(new GameTestCase(ID, "fifty_players", "Fifty players at radius 8 are scanned and summarised in time", 400, ctx -> {
            ctx.config().getComfort().scanRadius = 8;
            List<Bed> beds = new ArrayList<>();
            List<MockPlayer> players = new ArrayList<>();
            for (int row = 2; row <= 18; row += 4) {
                for (int column = 1; column <= 19; column += 2) {
                    Bed bed = ctx.bed(column, row);
                    beds.add(bed);
                    players.add(ctx.joinAt("Load" + players.size(), bed));
                }
            }
            ctx.then(() -> {
                long start = System.nanoTime();
                for (int i = 0; i < players.size(); i++) {
                    ComfortCalculator.invalidateCache(players.get(i).get());
                    ComfortCalculator.calculateComfortLevel(players.get(i).get(), beds.get(i).head());
                }
                long scanMs = (System.nanoTime() - start) / 1_000_000L;
                ctx.check(scanMs < SCAN_BUDGET_MS, "fifty scans at radius 8 took " + scanMs + " ms");

                Set<UUID> sleepers = new HashSet<>();
                for (MockPlayer player : players) sleepers.add(player.uuid());
                start = System.nanoTime();
                DailyStatsManager.showDailySummaryAndReset(ctx.server(), sleepers);
                long nightMs = (System.nanoTime() - start) / 1_000_000L;
                ctx.check(nightMs < NIGHT_BUDGET_MS, "the summary for fifty sleepers took " + nightMs + " ms");

                for (MockPlayer player : players) {
                    List<DailySummaryPacket> summaries = ctx.sent(player, DailySummaryPacket.class);
                    ctx.equal(1, summaries.size(), "summaries sent to " + player.name());
                    ctx.equal(players.size(), summaries.getFirst().summaries().size(), "lines in the summary of " + player.name());
                }
            });
        }));

        cases.add(new GameTestCase(ID, "cached_comfort_not_rescanned", "Asking for comfort again within five seconds reuses the scan", 100, ctx -> {
            Bed bed = ctx.bed(10, 10);
            MockPlayer player = ctx.joinAt("Asker", bed);
            ctx.then(() -> {
                ComfortCalculator.invalidateCache(player.get());
                int before = ApiEventLog.of("comfort", player.uuid()).size();
                for (int i = 0; i < 50; i++) ComfortCalculator.calculateComfortLevel(player.get(), bed.head());
                ctx.equal(1, ApiEventLog.of("comfort", player.uuid()).size() - before, "scans for fifty requests");
            });
        }));

        cases.add(new GameTestCase(ID, "quiet_while_nothing_changes", "Lying in bed sends no new HUD or sleep state packets", 200, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 4);
            MockPlayer sleeper = ctx.joinAt("Sleeper", bed);
            MockPlayer awake = ctx.join("Awake");
            int[] before = new int[3];
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(sleeper, bed)).idle(5).then(() -> {
                before[0] = ctx.sent(awake, SleepingPlayersPacket.class).size();
                before[1] = ctx.sent(sleeper, PlayerSleepStatePacket.class).size();
                before[2] = ctx.sent(awake, PlayerSleepStatePacket.class).size();
                ctx.check(before[0] > 0, "the awake player never heard someone went to bed");
            }).idle(60).then(() -> {
                ctx.equal(before[0], ctx.sent(awake, SleepingPlayersPacket.class).size(), "HUD packets while nothing changed");
                ctx.equal(before[1], ctx.sent(sleeper, PlayerSleepStatePacket.class).size(), "sleep state packets to the sleeper");
                ctx.equal(before[2], ctx.sent(awake, PlayerSleepStatePacket.class).size(), "sleep state packets to the awake player");
            });
        }));

        cases.add(new GameTestCase(ID, "join_sends_everything_once", "Joining sends the config, achievements and custom slides exactly once", 100, ctx -> {
            MockPlayer player = ctx.join("Newcomer");
            ctx.then(() -> {
                ctx.equal(1, ctx.sent(player, SyncConfigPacket.class).size(), "configs sent on joining");
                ctx.equal(1, ctx.sent(player, SyncAchievementsPacket.class).size(), "achievement lists sent on joining");
                ctx.equal(1, ctx.sent(player, UserContentPacket.class).size(), "custom slide packs sent on joining");
            });
        }));

        cases.add(new GameTestCase(ID, "one_sync_per_reload", "A reload sends every player exactly one new config", 100, ctx -> {
            MockPlayer first = ctx.join("First");
            MockPlayer second = ctx.join("Second");
            ctx.then(() -> {
                int firstBefore = ctx.sent(first, SyncConfigPacket.class).size();
                int secondBefore = ctx.sent(second, SyncConfigPacket.class).size();
                ctx.op("midnightthoughts reload config");
                ctx.equal(firstBefore + 1, ctx.sent(first, SyncConfigPacket.class).size(), "configs sent to the first player");
                ctx.equal(secondBefore + 1, ctx.sent(second, SyncConfigPacket.class).size(), "configs sent to the second player");
            });
        }));

        cases.add(new GameTestCase(ID, "no_idle_disk_writes", "Nothing is written to disk while players are just online", 300, ctx -> {
            Path stats = ctx.server().getWorldPath(LevelResource.ROOT).resolve("midnightthoughts_stats.json");
            Path config = MidnightThoughtsConfig.getConfigDir().resolve("midnightthoughts.json");
            ctx.join("Idler");
            ctx.join("Wanderer");
            FileTime[] old = new FileTime[2];
            ctx.idle(2).then(() -> {
                StatsStorage.flush();
                old[0] = touchOld(stats);
                old[1] = touchOld(config);
            }).idle(200).then(() -> {
                ctx.equal(old[0], modified(stats), "stats file time");
                ctx.equal(old[1], modified(config), "config file time");
            });
        }));
    }
}
