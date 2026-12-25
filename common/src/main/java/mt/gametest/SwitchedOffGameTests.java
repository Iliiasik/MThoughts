package mt.gametest;

import mt.gametest.TestContext.Bed;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.SleepingPlayersPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.UserContentPacket;
import mt.server.AchievementLoader;
import mt.server.MTServer;
import mt.server.StatsStorage;
import mt.server.WellRestedEffect;
import net.minecraft.stats.Stats;

import java.util.List;

@SuppressWarnings("resource")
final class SwitchedOffGameTests {

    private static final String ID = "switched_off";

    private SwitchedOffGameTests() {}

    static void register(List<TestCatalog.Category> categories, List<GameTestCase> cases) {
        categories.add(new TestCatalog.Category(ID, "Switched off modules", List.of(
                "without the summary, the MVP and experience no stats are kept, later nights start counting from zero",
                "without the summary achievements are neither unlocked nor announced, everything else still works",
                "without the summary the MVP and experience still count the real stats of the day",
                "with Well Rested off nobody gets the effect and a running one ends with its bonuses",
                "slides and achievements are sent only while the overlay and the summary use them",
                "hidden HUDs get no counters and no countdown, and catch up as soon as they are shown again")));

        cases.add(new GameTestCase(ID, "no_stats", "Nothing counts stats while nobody uses them", 1200, ctx -> {
            ctx.config().getUi().showSummary = false;
            ctx.config().getMvp().enabled = false;
            ctx.config().getExperience().enabled = false;
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Quiet", bed);
            player.get().awardStat(Stats.JUMP, 9);
            player.get().awardStat(Stats.MOB_KILLS, 20);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .waitFor("the morning", 400, () -> ctx.level().isDay() && !player.get().isSleeping())
                    .idle(2)
                    .then(() -> {
                        SleepGameTests.expectNoSummary(ctx, player);
                        ctx.equal(0, player.get().totalExperience, "experience");
                        ctx.check(StatsStorage.loadPlayerStats(ctx.server(), player.uuid()) == null, "stats were stored");
                        ctx.check(WellRestedEffect.hasEffect(player.get()), "Well Rested has its own switch and must still work");
                        ctx.config().getUi().showSummary = true;
                    })
                    .idle(2)
                    .then(() -> {
                        player.get().awardStat(Stats.JUMP, 4);
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night with the summary back on", player)
                    .then(() -> {
                        ctx.equal(4, ctx.summaryLine(ctx.lastSummary(player), player).jumps(), "jumps counted since switching on");
                        ctx.equal(0, ctx.summaryLine(ctx.lastSummary(player), player).mobsKilled(), "mobs from before switching on");
                    });
        }));

        cases.add(new GameTestCase(ID, "old_base_is_forgotten", "Days spent with the stats off are not added to the next summary", 1200, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer[] player = {ctx.joinAt("Returning", bed)};
            ctx.idle(2).then(() -> {
                player[0].leave();
                ctx.check(stored(ctx, player[0]).hasBase, "no base was stored on leaving");
                ctx.config().getUi().showSummary = false;
                ctx.config().getMvp().enabled = false;
                ctx.config().getExperience().enabled = false;
            }).idle(2).then(() -> {
                ctx.check(!stored(ctx, player[0]).hasBase, "the old base stayed");
                player[0] = ctx.rejoin(player[0], bed.standingSpot());
                player[0].get().awardStat(Stats.JUMP, 50);
                player[0].leave();
                ctx.config().getUi().showSummary = true;
            }).idle(2).then(() -> {
                player[0] = ctx.rejoin(player[0], bed.standingSpot());
                player[0].get().awardStat(Stats.JUMP, 3);
                ctx.night();
            }).idle(2).then(() -> ctx.sleepOrFail(player[0], bed))
                    .sleepThroughTheNight("the night to pass", player[0])
                    .then(() -> ctx.equal(3, ctx.summaryLine(ctx.lastSummary(player[0]), player[0]).jumps(), "jumps"));
        }));

        cases.add(new GameTestCase(ID, "no_summary_no_achievements", "Without the summary achievements are not unlocked", 1200, ctx -> {
            CommandGameTests.writeAchievements("{\"achievements\":[{\"id\":\"jumper\",\"name\":\"Jumper\",\"conditions\":{\"jumpsMin\":10}}]}");
            AchievementLoader.reload();
            ctx.config().getUi().showSummary = false;
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Hopper", bed);
            player.get().awardStat(Stats.JUMP, 15);
            player.get().awardStat(Stats.MOB_KILLS, 20);
            ctx.night();
            ctx.idle(2).then(() -> ctx.sleepOrFail(player, bed))
                    .waitFor("the morning", 400, () -> ctx.level().isDay() && !player.get().isSleeping())
                    .idle(2)
                    .then(() -> {
                        SleepGameTests.expectNoSummary(ctx, player);
                        ctx.equal(0, ApiEventLog.of("achievement", player.uuid()).size(), "achievement events");
                        ctx.equal(1, ApiEventLog.of("night", player.uuid()).size(), "completed nights");
                        ctx.check(player.get().totalExperience > 0, "experience has its own switch and must still work");
                        ctx.config().getUi().showSummary = true;
                        player.get().awardStat(Stats.JUMP, 15);
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night with the summary back on", player)
                    .then(() -> ctx.check(ctx.summaryLine(ctx.lastSummary(player), player).achievements().contains("jumper"),
                            "the achievement was used up while the summary was off"));
        }));

        cases.add(new GameTestCase(ID, "no_summary_still_scores", "Without the summary the MVP and experience use real stats", 1200, ctx -> {
            ctx.config().getUi().showSummary = false;
            ctx.config().getExperience().experiencePerPoint = 0.5f;
            Bed firstBed = SleepGameTests.litBed(ctx, 4);
            Bed secondBed = SleepGameTests.litBed(ctx, 16);
            MockPlayer first = ctx.joinAt("Runner", firstBed);
            MockPlayer second = ctx.joinAt("Sitter", secondBed);
            first.get().awardStat(Stats.JUMP, 200);
            ctx.night();
            ctx.idle(2).then(() -> {
                ctx.sleepOrFail(first, firstBed);
                ctx.sleepOrFail(second, secondBed);
            }).waitFor("the first morning", 400, () -> ctx.level().isDay() && !first.get().isSleeping()).idle(2).then(() -> {
                SleepGameTests.expectNoSummary(ctx, first);
                ctx.equal(1, ApiEventLog.of("mvp", first.uuid()).size(), "MVP events for 20 points");
                ctx.check(WellRestedEffect.isMvp(first.get()), "the MVP got no MVP bonus");
                ctx.equal(10, first.get().totalExperience, "experience for 20 points at 0.5");
                ctx.equal(0, second.get().totalExperience, "experience for an idle day");
                ctx.night();
            }).idle(2).then(() -> {
                ctx.sleepOrFail(first, firstBed);
                ctx.sleepOrFail(second, secondBed);
            }).waitFor("the second morning", 400, () -> ctx.level().isDay() && !first.get().isSleeping()).idle(2).then(() -> {
                ctx.equal(1, ApiEventLog.of("mvp", first.uuid()).size(), "MVP events after a day without points");
                ctx.equal(10, first.get().totalExperience, "the points of the first day were counted twice");
            });
        }));

        cases.add(new GameTestCase(ID, "no_well_rested", "With Well Rested off nobody gets or keeps the effect", 600, ctx -> {
            Bed bed = SleepGameTests.litBed(ctx, 10);
            MockPlayer player = ctx.joinAt("Tired", bed);
            ctx.then(() -> WellRestedEffect.applyToPlayer(player.get(), 3))
                    .idle(5)
                    .then(() -> {
                        ctx.check(!WellRestedGameTests.hasNoBonus(player.get()), "the effect gave no bonus, the test proves nothing");
                        ctx.config().getWellRested().enabled = false;
                    })
                    .idle(3)
                    .then(() -> {
                        ctx.check(WellRestedEffect.isClear(player.get()), "the effect kept running");
                        ctx.check(WellRestedGameTests.hasNoBonus(player.get()), "a bonus stayed");
                        ctx.night();
                    })
                    .idle(2)
                    .then(() -> ctx.sleepOrFail(player, bed))
                    .sleepThroughTheNight("the night to pass", player)
                    .then(() -> {
                        ctx.check(WellRestedEffect.isClear(player.get()), "the effect was given while switched off");
                        ctx.equal(0, ctx.summaryLine(ctx.lastSummary(player), player).wellRestedLevel(), "level in the summary");
                    });
        }));

        cases.add(new GameTestCase(ID, "content_only_when_used", "Slides and achievements are sent only while something shows them", 200, ctx -> {
            MockPlayer[] player = new MockPlayer[1];
            ctx.then(() -> {
                ctx.config().getSleepOverlay().enabled = false;
                ctx.config().getUi().showSummary = false;
                MTServer.syncConfig(ctx.server());
                player[0] = ctx.join("Newcomer");
                ctx.equal(0, ctx.sent(player[0], UserContentPacket.class).size(), "slides sent with the overlay off");
                ctx.equal(0, ctx.sent(player[0], SyncAchievementsPacket.class).size(), "achievements sent with the summary off");
                ctx.config().getSleepOverlay().enabled = true;
                MTServer.syncConfig(ctx.server());
                ctx.equal(1, ctx.sent(player[0], UserContentPacket.class).size(), "slides sent after switching the overlay on");
                ctx.equal(0, ctx.sent(player[0], SyncAchievementsPacket.class).size(), "achievements sent with the overlay on");
                ctx.config().getUi().showSummary = true;
                MTServer.syncConfig(ctx.server());
                MTServer.syncConfig(ctx.server());
                ctx.equal(1, ctx.sent(player[0], UserContentPacket.class).size(), "slides sent in total");
                ctx.equal(1, ctx.sent(player[0], SyncAchievementsPacket.class).size(), "achievements sent in total");
            });
        }));

        cases.add(new GameTestCase(ID, "hidden_huds", "Hidden HUDs get no packets and catch up when shown", 400, ctx -> {
            ctx.config().getUi().hideSleepingPlayersHud = true;
            ctx.config().getUi().hideWellRestedHud = true;
            MockPlayer player = ctx.join("Minimalist");
            int[] states = new int[1];
            ctx.then(() -> WellRestedEffect.applyToPlayer(player.get(), 2)).idle(5).then(() -> {
                states[0] = ctx.sent(player, PlayerSleepStatePacket.class).size();
                ctx.equal(0, ctx.sent(player, SleepingPlayersPacket.class).size(), "counters sent to a hidden HUD");
            }).idle(60).then(() -> {
                ctx.equal(states[0], ctx.sent(player, PlayerSleepStatePacket.class).size(), "countdown packets for a hidden HUD");
                ctx.config().getUi().hideSleepingPlayersHud = false;
                ctx.config().getUi().hideWellRestedHud = false;
            }).idle(3).then(() -> {
                ctx.equal(1, ctx.sent(player, SleepingPlayersPacket.class).size(), "counters sent after showing the HUD");
                ctx.equal(states[0] + 1, ctx.sent(player, PlayerSleepStatePacket.class).size(), "countdown sent after showing the HUD");
            });
        }));
    }

    private static StatsStorage.SavedPlayerStats stored(TestContext ctx, MockPlayer player) {
        return ctx.notNull(StatsStorage.loadPlayerStats(ctx.server(), player.uuid()), "the stored player");
    }
}
