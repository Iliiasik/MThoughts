package mt.gametest.client;

import mt.client.MTClient;
import mt.client.manager.WellRestedClientState;
import mt.config.MidnightThoughtsConfig;

import java.util.List;

final class SleepClientTests {
    private static final int OVERLAY_TIMEOUT = 40;
    private static final int VANILLA_DARKENING = 120;
    private static final int ANIMATION = 30;
    private static final Picture.Area LEFT_SIDE = new Picture.Area(0.0, 0.0, 0.2, 0.85);

    private SleepClientTests() {}

    private static boolean hidden() {
        return MTClient.overlay().shouldHideChat() && MTClient.overlay().shouldHideCrosshair()
                && MTClient.overlay().shouldHideHudMessages();
    }

    private static boolean shown() {
        return !MTClient.overlay().shouldHideChat() && !MTClient.overlay().shouldHideCrosshair()
                && !MTClient.overlay().shouldHideHudMessages();
    }

    static void hidesHud(ClientTestContext test) {
        test.check("nothing should be hidden before sleep", SleepClientTests::shown);
        ClientTestWorld.fallAsleep(test, false);
        test.waitFor("the chat and the crosshair to hide", OVERLAY_TIMEOUT, SleepClientTests::hidden);
        test.idle(VANILLA_DARKENING);
        test.then(() -> test.picture("asleep"));
        ClientTestWorld.getUp(test);
        test.waitFor("the chat and the crosshair to come back", OVERLAY_TIMEOUT, SleepClientTests::shown);
        test.idle(ANIMATION);
        test.then(() -> test.picture("awake"));
    }

    static void overlayOff(ClientTestContext test) {
        ClientTestWorld.fallAsleep(test, false);
        test.waitFor("the chat and the crosshair to hide", OVERLAY_TIMEOUT, SleepClientTests::hidden);
        test.config(config -> config.getSleepOverlay().enabled = false);
        test.waitFor("the chat and the crosshair to come back", OVERLAY_TIMEOUT, SleepClientTests::shown);
        test.check("the player should still sleep", () -> test.player().isSleeping());
        test.then(() -> test.picture("asleep-without-overlay"));
        ClientTestWorld.getUp(test);
        test.config(config -> config.getSleepOverlay().enabled = true);
        ClientTestWorld.fallAsleep(test, false);
        test.waitFor("the overlay to work again", OVERLAY_TIMEOUT, SleepClientTests::hidden);
    }

    static void starDust(ClientTestContext test) {
        test.config(config -> {
            config.getComfort().nightmareEnabled = false;
            config.getSleepOverlay().enableSpaceObjects = false;
            config.getSleepOverlay().enableStarDust = true;
            config.getSleepOverlay().enableNightmareGlow = false;
        });
        ClientTestWorld.fallAsleep(test, false);
        test.idle(VANILLA_DARKENING);
        test.check("the night should be ordinary", () -> !WellRestedClientState.isNightmareMode());
        checkAnimated(test, "star-dust-on", true);
        test.config(config -> config.getSleepOverlay().enableStarDust = false);
        checkAnimated(test, "star-dust-off", false);
    }

    static void nightmareGlow(ClientTestContext test) {
        test.config(config -> {
            config.getComfort().sleepBlockEnabled = false;
            config.getComfort().nightmareThreshold = MidnightThoughtsConfig.COMFORT_THRESHOLD_LIMIT;
            config.getSleepOverlay().enableStarDust = false;
            config.getSleepOverlay().enableNightmareGlow = true;
        });
        ClientTestWorld.fallAsleep(test, false);
        test.idle(VANILLA_DARKENING);
        test.check("the night should be a nightmare", WellRestedClientState::isNightmareMode);
        checkAnimated(test, "glow-on-star-dust-off", true);
        test.config(config -> {
            config.getSleepOverlay().enableStarDust = true;
            config.getSleepOverlay().enableNightmareGlow = false;
        });
        checkAnimated(test, "glow-off-star-dust-on", false);
    }

    private static void checkAnimated(ClientTestContext test, String name, boolean expected) {
        List<Picture> first = test.keep(() -> test.picture(name + "-1"));
        test.idle(ANIMATION);
        test.then(() -> test.checkChanged(name, first.getFirst(), test.picture(name + "-2"), LEFT_SIDE, expected));
    }
}
