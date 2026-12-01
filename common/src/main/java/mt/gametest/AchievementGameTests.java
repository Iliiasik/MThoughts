package mt.gametest;

import mt.gametest.TestContext.Bed;
import mt.network.packet.DailySummaryPacket;
import mt.server.AchievementLoader;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Set;

final class AchievementGameTests {

    private static final String ID = "achievements";

    private AchievementGameTests() {}

    static List<String> achievements(TestContext ctx, MockPlayer viewer, MockPlayer subject) {
        DailySummaryPacket summary = ctx.lastSummary(viewer);
        return ctx.summaryLine(summary, subject).achievements();
    }

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "Achievements", List.of(
                "personal records are announced from the second night on, only when beaten",
                "a weaker night announces nothing and the next better night beats the stored record",
                "a custom achievement is given exactly when its conditions hold and only once",
                "/midnightthoughts reload achievements makes new rules count on the next night",
                "empty conditions match any night, missing conditions never match, ranges include both ends",
                "several achievements earned in one night are all announced")));

        cases.add(new GameTestCase(ID, "records_from_the_second_night", "Personal records are announced from the second night on", 1200, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Walker", bed);
            player.get().awardStat(Stats.WALK_ONE_CM, 1000);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the first night", player)
                    .then(() -> {
                        ctx.equal(List.of(), achievements(ctx, player, player), "achievements on the first night");
                        player.get().awardStat(Stats.WALK_ONE_CM, 2000);
                        player.get().awardStat(Stats.BLOCK_MINED.get(Blocks.STONE), 3);
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the second night", player)
                    .then(() -> {
                        List<String> got = achievements(ctx, player, player);
                        ctx.check(got.contains("distance_record"), "no distance record: " + got);
                        ctx.check(got.contains("blocks_record"), "no blocks record: " + got);
                        ctx.check(!got.contains("mobs_record"), "a mobs record without any kills: " + got);
                    });
        }));

        cases.add(new GameTestCase(ID, "custom_conditions", "A custom achievement is given only when its conditions hold", 600, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":["
                    + "{\"id\":\"jumper\",\"name\":\"Jumper\",\"conditions\":{\"jumpsMin\":10}},"
                    + "{\"id\":\"pacifist\",\"name\":\"Pacifist\",\"conditions\":{\"mobsKilledEq\":0,\"deathsEq\":0}}]}");
            AchievementLoader.reload();
            Bed first = SleepGameTests.litBed(ctx, 4);
            Bed second = SleepGameTests.litBed(ctx, 16);
            MockPlayer hopper = ctx.joinAt("Hopper", first);
            MockPlayer hunter = ctx.joinAt("Hunter", second);
            hopper.get().awardStat(Stats.JUMP, 15);
            hunter.get().awardStat(Stats.JUMP, 5);
            hunter.get().awardStat(Stats.MOB_KILLS, 1);
            ctx.night();
            ctx.idle(2).then(() -> {
                ctx.sleepOrFail(hopper, first);
                ctx.sleepOrFail(hunter, second);
            }).sleepThroughTheNight("the night to pass", hopper).then(() -> {
                List<String> hopperGot = achievements(ctx, hopper, hopper);
                List<String> hunterGot = achievements(ctx, hopper, hunter);
                ctx.check(hopperGot.contains("jumper") && hopperGot.contains("pacifist"), "Hopper achievements: " + hopperGot);
                ctx.check(!hunterGot.contains("jumper") && !hunterGot.contains("pacifist"), "Hunter achievements: " + hunterGot);
            });
        }));

        cases.add(new GameTestCase(ID, "custom_given_once", "A custom achievement is announced only once", 1200, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":[{\"id\":\"jumper\",\"name\":\"Jumper\",\"conditions\":{\"jumpsMin\":10}}]}");
            AchievementLoader.reload();
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Hopper", bed);
            player.get().awardStat(Stats.JUMP, 15);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the first night", player)
                    .then(() -> {
                        ctx.check(achievements(ctx, player, player).contains("jumper"), "no achievement on the first night");
                        player.get().awardStat(Stats.JUMP, 15);
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the second night", player)
                    .then(() -> ctx.check(!achievements(ctx, player, player).contains("jumper"), "the achievement was announced twice"));
        }));

        cases.add(new GameTestCase(ID, "reload_adds_rules", "A rule added with reload achievements counts on the next night", 600, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Learner", bed);
            player.get().awardStat(Stats.JUMP, 12);
            ctx.then(() -> {
                CommandGameTests.writeAchievements("{\"achievements\":[{\"id\":\"springy\",\"name\":\"Springy\",\"conditions\":{\"jumpsMin\":10}}]}");
                ctx.check(ctx.op("midnightthoughts reload achievements").result() > 0, "the reload command failed");
                ctx.night();
            }).idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> ctx.check(achievements(ctx, player, player).contains("springy"), "the new rule did not count"));
        }));

        cases.add(new GameTestCase(ID, "records_only_when_beaten", "A record is announced only when the stored best is beaten", 2400, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Rival", bed);
            recordNight(ctx, player, bed, "the first night", 1000, 0, List.of());
            recordNight(ctx, player, bed, "the second night", 3000, 2, List.of("distance_record", "mobs_record"));
            recordNight(ctx, player, bed, "the third night", 2000, 1, List.of());
            recordNight(ctx, player, bed, "the fourth night", 3500, 0, List.of("distance_record"));
        }));

        cases.add(new GameTestCase(ID, "empty_and_missing_conditions", "Empty conditions match any night, missing conditions never match", 600, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":["
                    + "{\"id\":\"anything\",\"name\":\"Anything\",\"conditions\":{}},"
                    + "{\"id\":\"nothing\",\"name\":\"Nothing\"}]}");
            AchievementLoader.reload();
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Idle", bed);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> {
                        List<String> got = achievements(ctx, player, player);
                        ctx.check(got.contains("anything"), "empty conditions were not met: " + got);
                        ctx.check(!got.contains("nothing"), "missing conditions were met: " + got);
                    });
        }));

        cases.add(new GameTestCase(ID, "range_includes_both_ends", "A range of values includes both of its ends", 600, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":[{\"id\":\"ten\",\"name\":\"Ten\",\"conditions\":{\"jumpsMin\":10,\"jumpsMax\":12}}]}");
            AchievementLoader.reload();
            Bed low = SleepGameTests.litBed(ctx, 4);
            Bed high = SleepGameTests.litBed(ctx, 10);
            Bed over = SleepGameTests.litBed(ctx, 16);
            MockPlayer lower = ctx.joinAt("Lower", low);
            MockPlayer upper = ctx.joinAt("Upper", high);
            MockPlayer above = ctx.joinAt("Above", over);
            lower.get().awardStat(Stats.JUMP, 10);
            upper.get().awardStat(Stats.JUMP, 12);
            above.get().awardStat(Stats.JUMP, 13);
            ctx.night();
            ctx.idle(2).then(() -> {
                ctx.sleepOrFail(lower, low);
                ctx.sleepOrFail(upper, high);
                ctx.sleepOrFail(above, over);
            }).sleepThroughTheNight("the night to pass", lower).then(() -> {
                ctx.check(achievements(ctx, lower, lower).contains("ten"), "the lower end did not count");
                ctx.check(achievements(ctx, lower, upper).contains("ten"), "the upper end did not count");
                ctx.check(!achievements(ctx, lower, above).contains("ten"), "a value above the range counted");
            });
        }));

        cases.add(new GameTestCase(ID, "several_in_one_night", "Several achievements earned in one night are all announced", 600, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":["
                    + "{\"id\":\"jumper\",\"name\":\"Jumper\",\"conditions\":{\"jumpsMin\":5}},"
                    + "{\"id\":\"walker\",\"name\":\"Walker\",\"conditions\":{\"distanceWalkedMin\":5}},"
                    + "{\"id\":\"peaceful\",\"name\":\"Peaceful\",\"conditions\":{\"mobsKilledEq\":0}}]}");
            AchievementLoader.reload();
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Busy", bed);
            player.get().awardStat(Stats.JUMP, 6);
            player.get().awardStat(Stats.WALK_ONE_CM, 1000);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> {
                        List<String> got = achievements(ctx, player, player);
                        ctx.check(Set.copyOf(got).containsAll(Set.of("jumper", "walker", "peaceful")), "achievements of the night: " + got);
                        ctx.equal(3, ApiEventLog.of("achievement", player.uuid()).size(), "achievement events");
                    });
        }));
    }

    private static void recordNight(TestContext ctx, MockPlayer player, Bed bed, String what,
                                    int centimetres, int kills, List<String> expected) {
        ctx.then(() -> {
                    player.get().awardStat(Stats.WALK_ONE_CM, centimetres);
                    if (kills > 0) player.get().awardStat(Stats.MOB_KILLS, kills);
                    ctx.night();
                })
                .idle(2)
                .then(() -> ctx.sleepOrFail(player, bed))
                .sleepThroughTheNight(what, player)
                .then(() -> ctx.equal(expected, achievements(ctx, player, player).stream()
                        .filter(id -> id.endsWith("_record")).toList(), "records after " + what));
    }
}
