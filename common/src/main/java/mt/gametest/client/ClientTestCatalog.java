package mt.gametest.client;

import java.util.List;

final class ClientTestCatalog {
    static final List<ClientTestCase> CASES = List.of(
            new ClientTestCase("menu.layout", "every page fits the screen at every GUI scale",
                    false, MenuClientTests::layout),
            new ClientTestCase("menu.languages", "the menu fits the screen in all languages",
                    false, MenuClientTests::languages),
            new ClientTestCase("menu.save", "options changed in the main menu reach the file",
                    false, MenuClientTests::save),
            new ClientTestCase("menu.scoring", "points are switched off only when MVP and experience both are",
                    false, MenuClientTests::scoring),
            new ClientTestCase("menu.overlay_off", "a disabled overlay switches off all its options",
                    false, MenuClientTests::overlayOff),
            new ClientTestCase("menu.slides", "a typed slide is saved to the file and cut at 300 characters",
                    false, MenuClientTests::slides),
            new ClientTestCase("menu.numbers", "a number field ignores letters and blocks saving a wrong value",
                    false, MenuClientTests::numbers),
            new ClientTestCase("menu.in_world", "options changed in a world are saved through the server",
                    true, MenuClientTests::inWorld),
            new ClientTestCase("sleep.hides_hud", "sleep hides the chat and the crosshair, waking brings them back",
                    true, SleepClientTests::hidesHud),
            new ClientTestCase("sleep.chat", "the hidden chat is not drawn and does not react to the mouse",
                    true, SleepClientTests::chat),
            new ClientTestCase("sleep.messages", "titles and the action bar are hidden during sleep and have their own option",
                    true, SleepClientTests::messages),
            new ClientTestCase("sleep.fade_out", "the text and the space objects fade out to the very end",
                    true, SleepClientTests::fadeOut),
            new ClientTestCase("sleep.overlay_off", "the overlay can be switched off and on again during sleep",
                    true, SleepClientTests::overlayOff),
            new ClientTestCase("sleep.star_dust", "star dust is drawn on an ordinary night and has its own option",
                    true, SleepClientTests::starDust),
            new ClientTestCase("sleep.nightmare_glow", "nightmare glow does not depend on star dust",
                    true, SleepClientTests::nightmareGlow),
            new ClientTestCase("summary.after_night", "the summary opens after a slept night",
                    true, SummaryClientTests::afterNight),
            new ClientTestCase("summary.disabled", "a disabled summary does not open",
                    true, SummaryClientTests::disabled),
            new ClientTestCase("summary.screen", "the summary waits for the chat and turns pages in every theme",
                    true, SummaryClientTests::screen),
            new ClientTestCase("hud.sleeping_players", "the sleeping players HUD is on the chosen side, below effects",
                    true, HudClientTests::sleepingPlayers),
            new ClientTestCase("hud.well_rested", "the Well Rested HUD follows its position and style",
                    true, HudClientTests::wellRested),
            new ClientTestCase("hud.well_rested_timer", "the timer is right after the HUD was hidden",
                    true, HudClientTests::wellRestedTimer),
            new ClientTestCase("hud.comfort_tooltip", "the comfort tooltip follows its option and the comfort module",
                    true, HudClientTests::comfortTooltip),
            new ClientTestCase("modules.slides", "slides are in memory only while the overlay is on",
                    true, SwitchedOffClientTests::slides),
            new ClientTestCase("modules.comfort_requests", "the client asks for comfort only while something shows it",
                    true, SwitchedOffClientTests::comfortRequests)
    );

    private ClientTestCatalog() {}
}
