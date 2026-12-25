package mt.server;

import mt.config.MidnightThoughtsConfig;

import java.util.ArrayList;
import java.util.List;

public class AchievementCalculator {
    private static final MidnightThoughtsConfig CONFIG = MidnightThoughtsConfig.getInstance();
    private static final long RATE_PRECISION = 10_000L;

    public static List<String> calculateAchievements(
            DailyPlayerStats.DailyDelta delta,
            StatsStorage.SavedPlayerStats savedStats
    ) {
        List<String> achievementsToAnnounce = new ArrayList<>();

        int distance = delta.distanceWalked();
        int blocks = delta.blocksDestroyed();
        int mobs = delta.mobsKilled();

        if (savedStats.totalSleeps > 0) {
            if (distance > savedStats.recordDistance) {
                achievementsToAnnounce.add("distance_record");
                savedStats.recordDistance = distance;
            }
            if (blocks > savedStats.recordBlocks) {
                achievementsToAnnounce.add("blocks_record");
                savedStats.recordBlocks = blocks;
            }
            if (mobs > savedStats.recordMobs) {
                achievementsToAnnounce.add("mobs_record");
                savedStats.recordMobs = mobs;
            }
        }

        for (AchievementDefinition def : AchievementLoader.load()) {
            if (savedStats.unlockedAchievements.contains(def.id)) continue;
            if (conditionsHold(def.conditions, delta)) {
                achievementsToAnnounce.add(def.id);
                savedStats.unlockedAchievements.add(def.id);
            }
        }

        savedStats.totalSleeps++;

        return achievementsToAnnounce;
    }

    private static boolean conditionsHold(AchievementDefinition.Conditions c, DailyPlayerStats.DailyDelta delta) {
        if (c == null) return true;
        return matches(delta.deaths(), c.deathsEq, c.deathsMin, c.deathsMax)
                && matches(delta.mobsKilled(), c.mobsKilledEq, c.mobsKilledMin, c.mobsKilledMax)
                && matches(delta.blocksDestroyed(), c.blocksDestroyedEq, c.blocksDestroyedMin, c.blocksDestroyedMax)
                && matches(delta.distanceWalked(), c.distanceWalkedEq, c.distanceWalkedMin, c.distanceWalkedMax)
                && matches(delta.jumps(), c.jumpsEq, c.jumpsMin, c.jumpsMax)
                && matches(delta.damageDealt(), c.damageDealtEq, c.damageDealtMin, c.damageDealtMax);
    }

    private static boolean matches(int value, Integer eq, Integer min, Integer max) {
        return (eq == null || value == eq) && (min == null || value >= min) && (max == null || value <= max);
    }

    public static String recordStat(String id) {
        return switch (id) {
            case "distance_record" -> "distance";
            case "blocks_record" -> "blocks";
            case "mobs_record" -> "mobs";
            default -> null;
        };
    }

    public static int recordValue(String stat, StatsStorage.SavedPlayerStats saved) {
        return switch (stat) {
            case "distance" -> saved.recordDistance;
            case "blocks" -> saved.recordBlocks;
            default -> saved.recordMobs;
        };
    }

    public static String determineMvp(List<PlayerSummaryData> players) {
        MidnightThoughtsConfig.MvpSettings mvpSettings = CONFIG.getMvp();
        if (!mvpSettings.enabled || players.size() <= 1) return null;

        String mvpName = null;
        int highestScore = 0;
        int mvpCount = 0;

        for (PlayerSummaryData player : players) {
            int score = score(player);
            if (score > highestScore) {
                highestScore = score;
                mvpName = player.playerName();
                mvpCount = 1;
            } else if (score == highestScore) {
                mvpCount++;
            }
        }

        if (mvpCount > 1 || highestScore < mvpSettings.minScoreRequired) return null;
        return mvpName;
    }

    public static int experienceFor(PlayerSummaryData player) {
        MidnightThoughtsConfig.ExperienceSettings experience = CONFIG.getExperience();
        if (!experience.enabled) return 0;
        long rate = Math.round(experience.experiencePerPoint * (double) RATE_PRECISION);
        long limit = experience.maxExperiencePerSleep > 0
                ? experience.maxExperiencePerSleep
                : MidnightThoughtsConfig.EXPERIENCE_UNLIMITED;
        long amount = score(player) * rate / RATE_PRECISION;
        return (int) Math.max(0L, Math.min(amount, limit));
    }

    public static int score(PlayerSummaryData player) {
        MidnightThoughtsConfig.ScoringSettings scoring = CONFIG.getScoring();
        int score = 0;
        score += (player.distanceWalked() / 100) / 100 * scoring.pointsPerDistance100;
        score += player.blocksDestroyed() * scoring.pointsPerBlock;
        score += player.mobsKilled() * scoring.pointsPerMob;
        score += player.jumps() / 10 * scoring.pointsPerJump10;
        score -= player.deaths() * scoring.penaltyPerDeath;
        return Math.max(0, score);
    }

    public record PlayerSummaryData(
            String playerName, int blocksDestroyed, int distanceWalked,
            int mobsKilled, int deaths, int jumps
    ) {}
}
