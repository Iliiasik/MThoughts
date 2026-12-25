package mt.server;

import mt.config.MidnightThoughtsConfig;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AchievementCalculatorTest {

    private static final String[] STATS = {"deaths", "mobsKilled", "blocksDestroyed", "distanceWalked", "jumps", "damageDealt"};

    @TempDir
    static Path gameDir;

    private static String previousUserDir;

    @BeforeAll
    static void redirectGameDirectory() {
        previousUserDir = System.getProperty("user.dir");
        System.setProperty("user.dir", gameDir.toString());
    }

    @AfterAll
    static void restoreGameDirectory() {
        AchievementLoader.reload();
        MidnightThoughtsConfig.recreate();
        System.setProperty("user.dir", previousUserDir);
    }

    @BeforeEach
    void defaultConfig() throws IOException {
        MidnightThoughtsConfig.recreate();
        achievements("");
    }

    private static void achievements(String entries) throws IOException {
        Path file = MidnightThoughtsConfig.getConfigDir().resolve("achievements.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{\"achievements\":[" + entries + "]}", StandardCharsets.UTF_8);
        AchievementLoader.reload();
    }

    private static String achievement(String id, String conditions) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + id + "\",\"conditions\":{" + conditions + "}}";
    }

    private static DailyPlayerStats.DailyDelta stat(String stat, int value) {
        int[] values = new int[6];
        values[List.of(STATS).indexOf(stat)] = value;
        return new DailyPlayerStats.DailyDelta(values[2], values[3], values[1], values[0], values[4], values[5]);
    }

    private static DailyPlayerStats.DailyDelta night(int blocks, int distance, int mobs) {
        return new DailyPlayerStats.DailyDelta(blocks, distance, mobs, 0, 0, 0);
    }

    private static List<String> earned(DailyPlayerStats.DailyDelta delta) {
        return AchievementCalculator.calculateAchievements(delta, new StatsStorage.SavedPlayerStats());
    }

    @Test
    void everyStatChecksItsOwnExactValue() throws IOException {
        for (String stat : STATS) {
            achievements(achievement("exact", "\"" + stat + "Eq\":5"));
            assertEquals(List.of("exact"), earned(stat(stat, 5)), stat + " equal");
            assertEquals(List.of(), earned(stat(stat, 4)), stat + " below");
            assertEquals(List.of(), earned(stat(stat, 6)), stat + " above");
        }
    }

    @Test
    void everyStatChecksItsOwnRangeIncludingTheEdges() throws IOException {
        for (String stat : STATS) {
            achievements(achievement("range", "\"" + stat + "Min\":3,\"" + stat + "Max\":7"));
            assertEquals(List.of("range"), earned(stat(stat, 3)), stat + " at the minimum");
            assertEquals(List.of("range"), earned(stat(stat, 7)), stat + " at the maximum");
            assertEquals(List.of(), earned(stat(stat, 2)), stat + " below the minimum");
            assertEquals(List.of(), earned(stat(stat, 8)), stat + " above the maximum");
        }
    }

    @Test
    void allConditionsMustHoldTogether() throws IOException {
        achievements(achievement("hunter", "\"mobsKilledMin\":2,\"deathsEq\":0"));
        assertEquals(List.of("hunter"), earned(new DailyPlayerStats.DailyDelta(0, 0, 2, 0, 0, 0)));
        assertEquals(List.of(), earned(new DailyPlayerStats.DailyDelta(0, 0, 2, 1, 0, 0)), "died once");
        assertEquals(List.of(), earned(new DailyPlayerStats.DailyDelta(0, 0, 1, 0, 0, 0)), "one mob short");
    }

    @Test
    void anAchievementWithoutConditionsIsGivenOnTheFirstNight() throws IOException {
        achievements("{\"id\":\"welcome\",\"name\":\"Welcome\"}");
        assertEquals(List.of("welcome"), earned(night(0, 0, 0)));
    }

    @Test
    void anAchievementIsGivenOnlyOnce() throws IOException {
        achievements(achievement("jumper", "\"jumpsMin\":1"));
        StatsStorage.SavedPlayerStats saved = new StatsStorage.SavedPlayerStats();
        DailyPlayerStats.DailyDelta jumpy = stat("jumps", 3);
        assertEquals(List.of("jumper"), AchievementCalculator.calculateAchievements(jumpy, saved));
        assertEquals(Set.of("jumper"), saved.unlockedAchievements);
        assertEquals(List.of(), AchievementCalculator.calculateAchievements(jumpy, saved));
    }

    @Test
    void recordsStartFromTheSecondNight() {
        StatsStorage.SavedPlayerStats saved = new StatsStorage.SavedPlayerStats();
        assertEquals(List.of(), AchievementCalculator.calculateAchievements(night(5, 500, 2), saved), "first night");
        assertEquals(1, saved.totalSleeps);
        assertEquals(List.of("distance_record", "blocks_record", "mobs_record"),
                AchievementCalculator.calculateAchievements(night(6, 600, 3), saved));
        assertEquals(List.of(600, 6, 3), List.of(saved.recordDistance, saved.recordBlocks, saved.recordMobs));
        assertEquals(2, saved.totalSleeps);
    }

    @Test
    void tyingARecordIsNotANewRecord() {
        StatsStorage.SavedPlayerStats saved = new StatsStorage.SavedPlayerStats();
        saved.totalSleeps = 4;
        saved.recordDistance = 600;
        saved.recordBlocks = 6;
        saved.recordMobs = 3;
        assertEquals(List.of(), AchievementCalculator.calculateAchievements(night(6, 600, 3), saved));
        assertEquals(List.of("blocks_record"), AchievementCalculator.calculateAchievements(night(7, 599, 2), saved));
        assertEquals(List.of(600, 7, 3), List.of(saved.recordDistance, saved.recordBlocks, saved.recordMobs));
    }

    @Test
    void recordsKnowTheirStatAndValue() {
        StatsStorage.SavedPlayerStats saved = new StatsStorage.SavedPlayerStats();
        saved.recordDistance = 11;
        saved.recordBlocks = 22;
        saved.recordMobs = 33;
        assertEquals("distance", AchievementCalculator.recordStat("distance_record"));
        assertEquals("blocks", AchievementCalculator.recordStat("blocks_record"));
        assertEquals("mobs", AchievementCalculator.recordStat("mobs_record"));
        assertNull(AchievementCalculator.recordStat("jumper"));
        assertEquals(List.of(11, 22, 33), List.of(AchievementCalculator.recordValue("distance", saved),
                AchievementCalculator.recordValue("blocks", saved), AchievementCalculator.recordValue("mobs", saved)));
    }

    @Test
    void scoreCountsEveryStatWithItsWeight() {
        MidnightThoughtsConfig.ScoringSettings scoring = MidnightThoughtsConfig.getInstance().getScoring();
        scoring.pointsPerDistance100 = 2;
        scoring.pointsPerBlock = 3;
        scoring.pointsPerMob = 5;
        scoring.pointsPerJump10 = 7;
        scoring.penaltyPerDeath = 11;
        assertEquals(2 * 2 + 3 * 4 + 5 * 6 + 7 * 3 - 11,
                AchievementCalculator.score(new AchievementCalculator.PlayerSummaryData("P", 4, 20_000, 6, 1, 39)));
        assertEquals(0, AchievementCalculator.score(new AchievementCalculator.PlayerSummaryData("P", 0, 0, 0, 3, 0)),
                "deaths never push the score below zero");
    }

    @Test
    void aLimitOfOneExperienceIsStillALimit() {
        MidnightThoughtsConfig.getInstance().getScoring().pointsPerBlock = 1;
        MidnightThoughtsConfig.getInstance().getExperience().maxExperiencePerSleep = 1;
        assertEquals(1, AchievementCalculator.experienceFor(new AchievementCalculator.PlayerSummaryData("P", 5000, 0, 0, 0, 0)));
        MidnightThoughtsConfig.getInstance().getExperience().maxExperiencePerSleep = 0;
        assertEquals(150, AchievementCalculator.experienceFor(new AchievementCalculator.PlayerSummaryData("P", 5000, 0, 0, 0, 0)),
                "zero means no limit");
    }

    @Test
    void anMvpNeedsExactlyTheMinimumScore() {
        MidnightThoughtsConfig.MvpSettings mvp = MidnightThoughtsConfig.getInstance().getMvp();
        mvp.minScoreRequired = 4;
        MidnightThoughtsConfig.getInstance().getScoring().pointsPerBlock = 1;
        AchievementCalculator.PlayerSummaryData idle = new AchievementCalculator.PlayerSummaryData("Idle", 0, 0, 0, 0, 0);
        assertEquals("Miner", AchievementCalculator.determineMvp(
                List.of(new AchievementCalculator.PlayerSummaryData("Miner", 4, 0, 0, 0, 0), idle)));
        assertNull(AchievementCalculator.determineMvp(
                List.of(new AchievementCalculator.PlayerSummaryData("Miner", 3, 0, 0, 0, 0), idle)));
    }
}
