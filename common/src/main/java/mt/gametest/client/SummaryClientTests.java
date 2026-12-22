package mt.gametest.client;

import mt.client.MTClient;
import mt.client.ui.summary.DailySummaryScreen;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.DailySummaryPacket;
import net.minecraft.client.gui.screens.ChatScreen;

import java.util.List;

final class SummaryClientTests {
    private static final int NIGHT_TIMEOUT = 300;
    private static final int OPEN_TIMEOUT = 40;
    private static final int COUNTING = 60;
    private static final Picture.Area EVERYTHING = new Picture.Area(0.0, 0.0, 1.0, 1.0);

    private SummaryClientTests() {}

    static void afterNight(ClientTestContext test) {
        ClientTestWorld.fallAsleep(test, true);
        test.waitFor("the summary after the night", NIGHT_TIMEOUT, () -> test.minecraft.screen instanceof DailySummaryScreen);
        test.idle(COUNTING);
        test.then(() -> test.picture("summary"));
        test.key(test.minecraft.options.keyInventory);
        test.check("the inventory key should close the summary", () -> test.minecraft.screen == null);
    }

    static void disabled(ClientTestContext test) {
        test.config(config -> config.getSummary().enabled = false);
        ClientTestWorld.fallAsleep(test, true);
        test.waitFor("the night to end", NIGHT_TIMEOUT, () -> !test.player().isSleeping());
        test.idle(COUNTING);
        test.check("no screen should open after the night", () -> test.minecraft.screen == null);
    }

    static void screen(ClientTestContext test) {
        List<DailySummaryPacket.PlayerDailySummary> cards = List.of(
                new DailySummaryPacket.PlayerDailySummary("Alex", 1234, 5678, 42, 1, 321, 987, 12, true,
                        List.of(), 150, 5),
                new DailySummaryPacket.PlayerDailySummary(test.minecraft.getUser().getName(), 7, 80, 3, 0, 12, 25, 12, false,
                        List.of(), 9, 2));
        for (String theme : MidnightThoughtsConfig.THEMES) {
            test.config(config -> config.getUi().theme = theme);
            test.then(() -> {
                test.minecraft.setScreen(new ChatScreen(""));
                MTClient.showSummary(cards);
            });
            test.idle(COUNTING);
            test.check("the summary should wait for the chat to close", () -> test.minecraft.screen instanceof ChatScreen);
            test.then(() -> test.minecraft.setScreen(null));
            test.waitFor("the summary after the chat", OPEN_TIMEOUT, () -> test.minecraft.screen instanceof DailySummaryScreen);
            test.idle(COUNTING);
            List<Picture> first = test.keep(() -> test.picture(theme + "-1"));
            test.key(test.minecraft.options.keyRight);
            test.idle(COUNTING);
            test.then(() -> test.checkChanged(theme + " next page", first.getFirst(), test.picture(theme + "-2"), EVERYTHING, true));
            test.key(test.minecraft.options.keyInventory);
            test.check("the inventory key should close the summary", () -> test.minecraft.screen == null);
        }
    }
}
