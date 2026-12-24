package mt.gametest.client;

import mt.client.manager.WellRestedClientState;
import mt.client.ui.hud.SleepingPlayersHud;
import mt.common.SupportedLanguages;
import mt.config.MidnightThoughtsConfig;
import mt.server.WellRestedEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.List;
import java.util.Map;

final class HudClientTests {
    private static final int FADE = 20;
    private static final int HEALTH_BLINK = 60;
    private static final int HIDDEN = 100;
    private static final int RESYNC = 25;
    private static final int TIMER_TOLERANCE = 25;
    private static final int LEVEL = 3;
    private static final int EFFECT_ICONS_BOTTOM = 51;

    private static final Picture.Area TOP_LEFT = new Picture.Area(0.0, 0.0, 0.25, 0.45);
    private static final Picture.Area TOP_RIGHT = new Picture.Area(0.75, 0.0, 1.0, 0.45);
    private static final Picture.Area ABOVE_HOTBAR = new Picture.Area(0.0, 0.0, 1.0, 0.8);
    private static final Map<String, Picture.Area> WELL_RESTED_PLACES = Map.of(
            MidnightThoughtsConfig.HUD_POSITION_LEFT, new Picture.Area(0.0, 0.93, 0.25, 1.0),
            MidnightThoughtsConfig.HUD_POSITION_BAR, new Picture.Area(0.5, 0.78, 0.75, 0.85),
            MidnightThoughtsConfig.HUD_POSITION_RIGHT, new Picture.Area(0.75, 0.93, 1.0, 1.0));

    private HudClientTests() {}

    static void sleepingPlayers(ClientTestContext test) {
        List<Picture> empty = test.keep(() -> test.picture("hidden"));
        showSleeping(test, 1);
        test.then(() -> {
            Picture left = test.picture("left");
            test.checkChanged("on the left, left side", empty.getFirst(), left, TOP_LEFT, true);
            test.checkChanged("on the left, right side", empty.getFirst(), left, TOP_RIGHT, false);
        });
        test.config(config -> config.getUi().sleepingPlayersHudPosition = MidnightThoughtsConfig.HUD_POSITION_RIGHT);
        test.then(() -> {
            Picture right = test.picture("right");
            test.checkChanged("on the right, left side", empty.getFirst(), right, TOP_LEFT, false);
            test.checkChanged("on the right, right side", empty.getFirst(), right, TOP_RIGHT, true);
        });
        showSleeping(test, 0);
        test.server("add effects", player -> {
            player.addEffect(new MobEffectInstance(MobEffects.LUCK, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.UNLUCK, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
        });
        test.idle(FADE);
        List<Picture> effects = test.keep(() -> test.picture("effects"));
        showSleeping(test, 1);
        test.then(() -> {
            Picture both = test.picture("effects-and-right");
            double iconsBottom = (double) EFFECT_ICONS_BOTTOM / test.minecraft.getWindow().getGuiScaledHeight();
            test.checkChanged("over the effect icons", effects.getFirst(), both,
                    new Picture.Area(TOP_RIGHT.left(), 0.0, 1.0, iconsBottom), false);
            test.checkChanged("below the effect icons", effects.getFirst(), both,
                    new Picture.Area(TOP_RIGHT.left(), iconsBottom, 1.0, TOP_RIGHT.bottom()), true);
        });
        showSleeping(test, 0);
    }

    private static void showSleeping(ClientTestContext test, int sleeping) {
        test.then(() -> SleepingPlayersHud.updateSleepingCount(sleeping, 3));
        test.idle(FADE);
    }

    static void wellRested(ClientTestContext test) {
        test.config(config -> config.getUi().hideWellRestedHud = true);
        test.server("apply Well Rested", player -> WellRestedEffect.applyToPlayer(player, LEVEL));
        test.idle(HEALTH_BLINK);
        List<Picture> hidden = test.keep(() -> test.picture("hidden"));
        for (String position : MidnightThoughtsConfig.HUD_POSITIONS) {
            test.config(config -> {
                config.getUi().hideWellRestedHud = false;
                config.getUi().wellRestedHudPosition = position;
            });
            test.then(() -> {
                Picture picture = test.picture(position);
                WELL_RESTED_PLACES.forEach((place, area) -> test.checkChanged("position " + position + ", place " + place,
                        hidden.getFirst(), picture, area, place.equals(position)));
            });
        }
        List<Picture> moonlight = test.keep(() -> test.picture("moonlight"));
        test.config(config -> config.getUi().wellRestedHudStyle = MidnightThoughtsConfig.HUD_STYLE_AMBER);
        test.then(() -> test.checkChanged("amber instead of moonlight", moonlight.getFirst(), test.picture("amber"),
                WELL_RESTED_PLACES.get(MidnightThoughtsConfig.HUD_POSITION_RIGHT), true));
    }

    static void wellRestedTimer(ClientTestContext test) {
        test.server("apply Well Rested", player -> WellRestedEffect.applyToPlayer(player, LEVEL));
        test.waitFor("the client to know about Well Rested", RESYNC, WellRestedClientState::isActive);
        test.check("the level should be " + LEVEL, () -> WellRestedClientState.getLevel() == LEVEL);
        test.config(config -> config.getUi().hideWellRestedHud = true);
        test.idle(HIDDEN);
        test.config(config -> config.getUi().hideWellRestedHud = false);
        test.idle(RESYNC);
        test.server("compare the timers", player -> {
            int server = WellRestedEffect.getTicksRemaining(player);
            int client = WellRestedClientState.getTicksRemaining();
            test.note("server " + server + " ticks, client " + client + " ticks");
            if (Math.abs(server - client) > TIMER_TOLERANCE) {
                throw new AssertionError("the client shows " + client + " ticks, the server has " + server);
            }
        });
    }

    static void comfortTooltip(ClientTestContext test) {
        test.config(config -> config.getPersonal().showComfortTooltip = false);
        test.then(() -> ClientTestWorld.lookAtBed(test));
        test.hold(test.minecraft.options.keyShift);
        test.idle(HEALTH_BLINK);
        List<Picture> without = test.keep(() -> test.picture("option-off"));
        test.config(config -> config.getPersonal().showComfortTooltip = true);
        test.idle(HEALTH_BLINK);
        test.then(() -> test.checkChanged("the tooltip is shown", without.getFirst(), test.picture("shown"), ABOVE_HOTBAR, true));
        for (String language : List.of("ru_ru", "zh_cn")) {
            test.language(language);
            test.idle(HEALTH_BLINK);
            test.then(() -> test.picture("shown-" + language));
        }
        test.language(SupportedLanguages.DEFAULT);
        test.config(config -> {
            MidnightThoughtsConfig.ComfortWeights weights = config.getComfort().weights;
            weights.lighting = -1;
            weights.carpet = -1;
            weights.furniture = -1;
            weights.decoration = -1;
            weights.structure = -1;
        });
        test.idle(HEALTH_BLINK);
        test.then(() -> test.checkChanged("the tooltip with nothing to list", without.getFirst(), test.picture("nothing"), ABOVE_HOTBAR, true));
        test.config(config -> config.getComfort().enabled = false);
        test.idle(HEALTH_BLINK);
        test.then(() -> test.checkChanged("comfort is disabled", without.getFirst(), test.picture("comfort-off"), ABOVE_HOTBAR, false));
    }
}
