package mt.server;

import mt.common.LocalizedText;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class AchievementDefinition {
    public static final int MAX_ID = 64;
    public static final int MAX_NAME = 48;
    public static final int MAX_TOOLTIP = 160;
    public static final int MAX_VALUE = 1_000_000_000;
    public static final Pattern ID_FORMAT = Pattern.compile("[a-z0-9_]+");

    public String id;
    public LocalizedText name;
    public LocalizedText tooltip;
    public Conditions conditions;

    public enum Problem {
        ID, NAME, RANGE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Problem problem() {
        if (id == null || !ID_FORMAT.matcher(id).matches()) return Problem.ID;
        if (name == null || name.isBlank()) return Problem.NAME;
        if (conditions == null) return null;
        for (Integer[] range : conditions.ranges()) {
            for (Integer value : range) {
                if (value != null && (value < 0 || value > MAX_VALUE)) return Problem.RANGE;
            }
            if (range[1] != null && range[2] != null && range[1] > range[2]) return Problem.RANGE;
        }
        return null;
    }

    public static class Conditions {
        public Integer deathsEq;
        public Integer deathsMin;
        public Integer deathsMax;

        public Integer mobsKilledEq;
        public Integer mobsKilledMin;
        public Integer mobsKilledMax;

        public Integer blocksDestroyedEq;
        public Integer blocksDestroyedMin;
        public Integer blocksDestroyedMax;

        public Integer distanceWalkedEq;
        public Integer distanceWalkedMin;
        public Integer distanceWalkedMax;

        public Integer jumpsEq;
        public Integer jumpsMin;
        public Integer jumpsMax;

        public Integer damageDealtEq;
        public Integer damageDealtMin;
        public Integer damageDealtMax;

        public List<Integer[]> ranges() {
            return List.of(
                    new Integer[]{deathsEq, deathsMin, deathsMax},
                    new Integer[]{mobsKilledEq, mobsKilledMin, mobsKilledMax},
                    new Integer[]{blocksDestroyedEq, blocksDestroyedMin, blocksDestroyedMax},
                    new Integer[]{distanceWalkedEq, distanceWalkedMin, distanceWalkedMax},
                    new Integer[]{jumpsEq, jumpsMin, jumpsMax},
                    new Integer[]{damageDealtEq, damageDealtMin, damageDealtMax});
        }
    }
}
