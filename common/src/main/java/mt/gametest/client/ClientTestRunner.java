package mt.gametest.client;

import mt.MTConstants;
import mt.client.ui.hud.SleepingPlayersHud;
import mt.config.MidnightThoughtsConfig;
import mt.gametest.TestHarness;
import mt.server.AchievementLoader;
import mt.server.MTServer;
import mt.server.UserContentInitializer;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.sounds.SoundSource;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletionException;

public final class ClientTestRunner {
    public static final String PROPERTY = "midnightthoughts.clientTests";

    private static final Logger LOGGER = MTConstants.LOGGER;
    private static final String EVERYTHING = "all";
    private static final int SETTLE = 15;

    private static boolean scheduled;
    private static boolean finished;
    private static ClientTestReport report;
    private static List<ClientTestCase> cases;
    private static Map<Path, String> cleanFiles;
    private static int index = -1;
    private static ClientTestContext context;

    private ClientTestRunner() {}

    public static boolean requested() {
        return System.getProperty(PROPERTY) != null;
    }

    public static void tick(String loader) {
        if (scheduled || finished) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (report == null && (minecraft.getOverlay() != null || minecraft.screen == null)) return;
        scheduled = true;
        minecraft.tell(() -> {
            scheduled = false;
            if (report == null) begin(minecraft, loader);
            else advance(minecraft);
        });
    }

    private static void advance(Minecraft minecraft) {
        minecraft.getToasts().clear();
        try {
            if (!context.advance()) return;
            Set<String> missing = LanguageWatch.takeMissing();
            if (!missing.isEmpty()) throw new AssertionError("texts without a translation: " + missing);
            report.passed(cases.get(index), context.notes());
        } catch (Throwable error) {
            fail(error);
        }
        context.releaseKeys();
        next(minecraft);
    }

    private static void fail(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        LOGGER.error("Client test {} failed", cases.get(index).id(), cause);
        report.failed(cases.get(index), context.notes(), cause);
        try {
            context.picture("failure");
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not save the picture of the failure", exception);
        }
    }

    private static void begin(Minecraft minecraft, String loader) {
        minecraft.options.onboardAccessibility = false;
        minecraft.options.pauseOnLostFocus = false;
        minecraft.options.graphicsMode().set(GraphicsStatus.FAST);
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.getTutorial().setStep(TutorialSteps.NONE);
        LanguageWatch.install();
        ClientPacketLog.install();
        MidnightThoughtsConfig.applyEdited(MidnightThoughtsConfig.defaults());
        cleanFiles = TestHarness.snapshotFiles();
        cases = selected();
        report = new ClientTestReport(loader, minecraft.gameDirectory.toPath(), cases);
        next(minecraft);
    }

    private static List<ClientTestCase> selected() {
        String filter = System.getProperty(PROPERTY);
        if (filter.isBlank() || filter.equals(EVERYTHING)) return ClientTestCatalog.CASES;
        List<String> prefixes = Arrays.stream(filter.split(",")).map(String::trim).filter(prefix -> !prefix.isEmpty()).toList();
        return ClientTestCatalog.CASES.stream()
                .filter(testCase -> prefixes.stream().anyMatch(testCase.id()::startsWith)).toList();
    }

    private static void next(Minecraft minecraft) {
        if (++index >= cases.size()) {
            finish(minecraft);
            return;
        }
        ClientTestCase testCase = cases.get(index);
        report.started(testCase);
        context = new ClientTestContext(report.pictures(testCase));
        prepare(minecraft, testCase.inWorld());
        testCase.body().accept(context);
    }

    private static void prepare(Minecraft minecraft, boolean inWorld) {
        context.then(() -> {
            context.setLanguage("en_us");
            context.setScale(0);
        });
        if (!inWorld) {
            context.then(() -> {
                leaveWorld(minecraft);
                minecraft.setScreen(new TitleScreen());
                restoreFiles();
            });
        } else {
            if (minecraft.level == null) ClientTestWorld.open(context);
            context.server("tidy up", player -> {
                ClientTestWorld.tidy(player);
                restoreFiles();
                MTServer.syncConfig(player.server);
            });
            context.waitFor("the player to get up", SETTLE * 4, () -> !context.player().isSleeping());
            context.idle(SETTLE);
            context.then(() -> {
                minecraft.setScreen(null);
                minecraft.gui.getChat().clearMessages(true);
                minecraft.gui.clear();
                minecraft.gui.resetTitleTimes();
                SleepingPlayersHud.reset();
            });
        }
        context.idle(SETTLE);
    }

    private static void restoreFiles() {
        TestHarness.restoreFiles(cleanFiles);
        MidnightThoughtsConfig.reload();
        AchievementLoader.reload();
        UserContentInitializer.invalidateCache();
    }

    private static void leaveWorld(Minecraft minecraft) {
        if (minecraft.level == null) return;
        minecraft.level.disconnect();
        minecraft.clearLevel();
    }

    private static void finish(Minecraft minecraft) {
        finished = true;
        report.finish();
        leaveWorld(minecraft);
        if (report.allPassed()) minecraft.stop();
        else System.exit(1);
    }
}
