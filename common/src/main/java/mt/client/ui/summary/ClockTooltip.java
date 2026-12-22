package mt.client.ui.summary;

import mt.config.MidnightThoughtsConfig;
import mt.integration.eclipticseasons.EclipticSeasonsCompat;
import mt.integration.sereneseasons.SeasonsCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class ClockTooltip {

    private static final String DAY_KEY = "midnightthoughts.summary.season_day";
    private static final String MOON_KEY = "midnightthoughts.summary.moon.";
    private static final long DAY_TICKS = 24000L;
    private static final String[] PHASES = {
            "full_moon", "waning_gibbous", "last_quarter", "waning_crescent",
            "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous"
    };

    private ClockTooltip() {}

    public static List<String> lines() {
        MidnightThoughtsConfig config = MidnightThoughtsConfig.getInstance();
        List<String> lines = new ArrayList<>(5);

        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) lines.add(Component.translatable(MOON_KEY + PHASES[sleptPhase(level.getDayTime())]).getString());

        SeasonsCompat.SeasonInfo season = config.isSereneSeasonsIntegration() ? SeasonsCompat.current() : null;
        if (season != null && I18n.exists(season.nameKey())) {
            lines.add(Component.translatable(season.nameKey()).getString());
            lines.add(Component.translatable(SeasonsCompat.DAY_KEY, season.day(), season.totalDays()).getString());
        }

        EclipticSeasonsCompat.TermInfo term = config.isEclipticSeasonsIntegration() ? EclipticSeasonsCompat.current() : null;
        if (term != null) {
            lines.add(term.name());
            lines.add(Component.translatable(DAY_KEY, term.day(), term.totalDays()).getString());
        }

        return lines;
    }

    static int sleptPhase(long dayTime) {
        return (int) Math.floorMod(Math.floorDiv(dayTime, DAY_TICKS) - 1, (long) PHASES.length);
    }
}
