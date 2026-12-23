package mt.gametest.client;

import mt.client.MTClient;
import mt.client.manager.WellRestedClientState;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.network.chat.Component;

import java.util.List;

final class SleepClientTests {
    private static final int OVERLAY_TIMEOUT = 40;
    private static final int VANILLA_DARKENING = 120;
    private static final int ANIMATION = 30;
    private static final int REACTION = 5;
    private static final Picture.Area LEFT_SIDE = new Picture.Area(0.0, 0.0, 0.2, 0.85);
    private static final Picture.Area TITLE = new Picture.Area(0.25, 0.3, 0.75, 0.6);
    private static final Picture.Area ACTION_BAR = new Picture.Area(0.25, 0.7, 0.75, 0.8);
    private static final int TITLE_TICKS = 200;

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

    static void messages(ClientTestContext test) {
        test.config(config -> {
            MidnightThoughtsConfig.SleepOverlaySettings overlay = config.getSleepOverlay();
            overlay.enableStarDust = false;
            overlay.enableSpaceObjects = false;
            overlay.enableImage = false;
            overlay.showSlideProgress = false;
            overlay.textOpacity = 0.0f;
        });
        ClientTestWorld.fallAsleep(test, false);
        test.idle(VANILLA_DARKENING);
        List<Picture> clean = test.keep(() -> test.picture("clean"));
        showMessages(test);
        checkMessages(test, clean, "hidden", false);
        test.config(config -> config.getSleepOverlay().hideHudMessagesWhenSleeping = false);
        checkMessages(test, clean, "option-off", true);
        test.config(config -> config.getSleepOverlay().hideHudMessagesWhenSleeping = true);
        ClientTestWorld.getUp(test);
        test.waitFor("the overlay to fade out", OVERLAY_TIMEOUT, SleepClientTests::shown);
        test.idle(ANIMATION);
        List<Picture> awake = test.keep(() -> test.picture("awake-with-messages"));
        test.then(test.minecraft.gui::clear);
        test.idle(REACTION);
        test.then(() -> test.checkChanged("the title is back after waking", awake.getFirst(), test.picture("awake"), TITLE, true));
    }

    private static void showMessages(ClientTestContext test) {
        test.then(() -> {
            test.minecraft.gui.setTimes(0, TITLE_TICKS, 0);
            test.minecraft.gui.setTitle(Component.literal("Title"));
            test.minecraft.gui.setSubtitle(Component.literal("Subtitle"));
            test.minecraft.gui.setOverlayMessage(Component.literal("Action bar message"), false);
        });
        test.idle(REACTION);
    }

    private static void checkMessages(ClientTestContext test, List<Picture> clean, String name, boolean expected) {
        test.then(() -> {
            Picture picture = test.picture(name);
            test.checkChanged("title, " + name, clean.getFirst(), picture, TITLE, expected);
            test.checkChanged("action bar, " + name, clean.getFirst(), picture, ACTION_BAR, expected);
        });
    }

    static void overlayOff(ClientTestContext test) {
        ClientTestWorld.fallAsleep(test, false);
        test.waitFor("the chat and the crosshair to hide", OVERLAY_TIMEOUT, SleepClientTests::hidden);
        test.config(config -> config.getSleepOverlay().enabled = false);
        test.waitFor("the chat and the crosshair to come back", OVERLAY_TIMEOUT, SleepClientTests::shown);
        test.check("the player should still sleep", () -> test.player().isSleeping());
        test.then(() -> test.picture("asleep-without-overlay"));
        test.config(config -> config.getSleepOverlay().enabled = true);
        test.waitFor("the overlay to return during the same sleep", OVERLAY_TIMEOUT, SleepClientTests::hidden);
        test.check("the player should still sleep", () -> test.player().isSleeping());
        test.idle(ANIMATION);
        test.then(() -> test.picture("asleep-with-overlay-again"));
        ClientTestWorld.getUp(test);
        test.waitFor("the chat and the crosshair to come back after waking", OVERLAY_TIMEOUT, SleepClientTests::shown);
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
