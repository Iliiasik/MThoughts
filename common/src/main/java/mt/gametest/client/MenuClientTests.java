package mt.gametest.client;

import mt.common.SupportedLanguages;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.server.UserContentInitializer;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.TitleScreen;

import java.util.List;
import java.util.stream.IntStream;

import static mt.gametest.client.ClientTestContext.MENU;
import static mt.gametest.client.ClientTestContext.OPTION;

final class MenuClientTests {
    private static final String EDITOR = MENU + "editor.";
    private static final String SAVE = MENU + "save";
    private static final String DURATION = EDITOR + "well_rested.duration";
    private static final String SLIDE_TEXT = EDITOR + "text";
    private static final List<String> TABS = List.of("sleep_overlay", "interface", "scoring", "comfort", "server",
            "integrations", "personal", "editor");
    private static final List<String> EDITORS = List.of("slides", "achievements", "well_rested");
    private static final List<String> TRANSLATED_TABS = List.of("sleep_overlay", "interface", "scoring", "personal");
    private static final int SLIDES = EDITORS.indexOf("slides");
    private static final int WELL_RESTED = EDITORS.indexOf("well_rested");
    private static final String SLIDE = "A slide typed by the client test " + System.nanoTime();
    private static final int WAIT_FOR_SERVER = 60;
    private static final int SAVE_ANSWER = 10;

    private MenuClientTests() {}

    static void layout(ClientTestContext test) {
        test.openMenu();
        everyScale(test, "main");
        for (String tab : TABS) {
            test.openTab(tab);
            everyScale(test, tab);
            test.back();
        }
        test.openTab("editor");
        for (int i = 0; i < EDITORS.size(); i++) {
            test.openEditor(i);
            everyScale(test, "editor-" + EDITORS.get(i));
            test.back();
        }
    }

    private static void everyScale(ClientTestContext test, String page) {
        for (int scale : IntStream.rangeClosed(1, test.largestScale()).toArray()) {
            test.scale(scale);
            test.lookThrough(page + "-scale-" + scale);
        }
        test.scale(0);
    }

    static void languages(ClientTestContext test) {
        test.openMenu();
        everyLanguage(test, "main");
        for (String tab : TRANSLATED_TABS) {
            test.openTab(tab);
            everyLanguage(test, tab);
            test.back();
        }
    }

    private static void everyLanguage(ClientTestContext test, String page) {
        for (String language : SupportedLanguages.codes()) {
            test.language(language);
            test.lookThrough(language + "-" + page);
        }
        test.language(SupportedLanguages.DEFAULT);
    }

    static void save(ClientTestContext test) {
        test.openMenu();
        test.openTab("interface");
        test.check("saving should be impossible before a change", () -> !test.widget(SAVE).active);
        test.press(OPTION + "enable_daily_summary");
        test.press(OPTION + "sleeping_hud_position");
        test.press(SAVE);
        test.check("the summary should be disabled in the file", () -> !test.savedConfig().getSummary().enabled);
        test.check("the sleeping players HUD should be on the right in the file",
                () -> test.savedConfig().getUi().sleepingPlayersHudPosition.equals(MidnightThoughtsConfig.HUD_POSITION_RIGHT));
        test.press("gui.done");
        test.check("the menu should close without questions", () -> test.minecraft.screen instanceof TitleScreen);
    }

    static void scoring(ClientTestContext test) {
        test.openMenu();
        test.openTab("scoring");
        test.checkOption("points_mob", true);
        test.press(OPTION + "mvp_enabled");
        test.checkOption("mvp_min_score", false);
        test.checkOption("points_mob", true);
        test.press(OPTION + "experience_enabled");
        test.checkOption("max_experience", false);
        test.checkOption("points_mob", false);
        test.then(() -> test.picture("both-off"));
        test.press(OPTION + "mvp_enabled");
        test.checkOption("points_mob", true);
        test.checkOption("max_experience", false);
        test.slideToEnd(OPTION + "points_mob");
        test.slideToEnd(OPTION + "points_jump");
        test.press(SAVE);
        test.check("the points for a mob should be at the maximum in the file",
                () -> test.savedConfig().getScoring().pointsPerMob == MidnightThoughtsConfig.MOB_POINTS_MAX);
        test.check("the points for jumps should be at the maximum in the file",
                () -> test.savedConfig().getScoring().pointsPerJump10 == MidnightThoughtsConfig.POINTS_MAX);
    }

    static void overlayOff(ClientTestContext test) {
        List<String> options = List.of("enable_image", "enable_star_dust", "enable_space_objects", "enable_nightmare_glow",
                "show_slide_progress", "hide_chat_when_sleeping");
        test.openMenu();
        test.openTab("sleep_overlay");
        for (String option : options) test.checkOption(option, true);
        test.press(OPTION + "enable_star_dust");
        test.press(OPTION + "enable_overlay");
        for (String option : options) test.checkOption(option, false);
        test.then(() -> test.picture("off"));
        test.press(SAVE);
        test.check("the overlay should be disabled in the file", () -> !test.savedConfig().getSleepOverlay().enabled);
        test.check("star dust should be disabled in the file", () -> !test.savedConfig().getSleepOverlay().enableStarDust);
        test.check("nightmare glow should stay enabled in the file",
                () -> test.savedConfig().getSleepOverlay().enableNightmareGlow);
    }

    static void slides(ClientTestContext test) {
        String category = UserContentInitializer.CATEGORIES.getFirst();
        test.openMenu();
        test.openTab("editor");
        test.openEditor(SLIDES);
        test.type(SLIDE_TEXT, SLIDE);
        test.then(() -> test.picture("typed"));
        test.press(EDITOR + "add");
        test.press(SAVE);
        test.check("the slide should be in the file", () -> UserContentInitializer.readEntries(SupportedLanguages.DEFAULT, category)
                .stream().map(UserSlide::text).anyMatch(SLIDE::equals));
        test.type(SLIDE_TEXT, "a".repeat(UserContentInitializer.MAX_ENTRY_LENGTH + 20));
        test.check("the text should stop at the limit", () -> ((MultiLineEditBox) test.widget(SLIDE_TEXT)).getValue().length() == UserContentInitializer.MAX_ENTRY_LENGTH);
        test.then(() -> test.picture("limit"));
    }

    static void numbers(ClientTestContext test) {
        test.openMenu();
        test.openTab("editor");
        test.openEditor(WELL_RESTED);
        test.type(DURATION, "a4b5");
        test.check("letters should be ignored", () -> ((EditBox) test.widget(DURATION)).getValue().equals("45"));
        test.type(DURATION, "0");
        test.check("saving should be impossible with a wrong value", () -> !test.widget(SAVE).active);
        test.then(() -> test.picture("wrong"));
        test.type(DURATION, "45");
        test.press(SAVE);
        test.check("the duration should be in the file",
                () -> test.savedConfig().getWellRested().getLevel(1).durationMinutes == 45);
    }

    static void inWorld(ClientTestContext test) {
        test.openMenu();
        test.openTab("interface");
        test.press(OPTION + "sleeping_hud_position");
        test.press(OPTION + "hide_well_rested_hud");
        test.checkOption("hud_style", false);
        test.press(SAVE);
        test.waitFor("the server to save the options", WAIT_FOR_SERVER, () -> test.savedConfig().getUi().hideWellRestedHud);
        test.check("the sleeping players HUD should be on the right in the file",
                () -> test.savedConfig().getUi().sleepingPlayersHudPosition.equals(MidnightThoughtsConfig.HUD_POSITION_RIGHT));
        test.idle(SAVE_ANSWER);
        test.press("gui.done");
        test.check("the menu should close without questions", () -> test.minecraft.screen == null);
    }
}
