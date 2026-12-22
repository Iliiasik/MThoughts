package mt.gametest.client;

import mt.client.ui.config.MidnightThoughtsConfigScreen;
import mt.config.MidnightThoughtsConfig;
import mt.server.MTServer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ClientTestContext {
    static final String MENU = "screen.midnightthoughts.config.";
    static final String OPTION = "option.midnightthoughts.";

    private static final int REACTION = 5;
    private static final int MENU_TRANSITION = 20;
    private static final int PRESS_TIMEOUT = 100;
    private static final int SERVER_TIMEOUT = 200;
    private static final int LOOK_THROUGH_TIMEOUT = 200;
    private static final int LOOK_THROUGH_STEP = 4;

    private record Step(String what, int timeout, BooleanSupplier body) {}

    final Minecraft minecraft = Minecraft.getInstance();
    private final Path pictures;
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<KeyMapping> held = new HashSet<>();
    private final List<String> notes = new ArrayList<>();
    private int waited;

    ClientTestContext(Path pictures) {
        this.pictures = pictures;
    }

    private Screen screen() {
        return Objects.requireNonNull(minecraft.screen, "no screen is open");
    }

    LocalPlayer player() {
        return Objects.requireNonNull(minecraft.player, "the player is not in the world");
    }

    List<String> notes() {
        return notes;
    }

    boolean advance() {
        for (KeyMapping key : held) key.setDown(true);
        Step step = steps.peek();
        if (step == null) return true;
        if (step.body.getAsBoolean()) {
            steps.poll();
            waited = 0;
        } else if (++waited > step.timeout) {
            throw new AssertionError("gave up after " + waited + " ticks: " + step.what + ", open screen: " + screenName());
        }
        return false;
    }

    private String screenName() {
        return minecraft.screen == null ? "none" : minecraft.screen.getClass().getSimpleName();
    }

    void then(Runnable action) {
        steps.add(new Step("run an action", 0, () -> {
            action.run();
            return true;
        }));
    }

    void waitFor(String what, int timeout, BooleanSupplier ready) {
        steps.add(new Step(what, timeout, ready));
    }

    void idle(int ticks) {
        int[] left = {ticks};
        steps.add(new Step("wait " + ticks + " ticks", ticks, () -> --left[0] <= 0));
    }

    void check(String what, BooleanSupplier condition) {
        then(() -> {
            if (!condition.getAsBoolean()) throw new AssertionError(what);
        });
    }

    void note(String text) {
        notes.add(text);
    }

    void server(String what, Consumer<ServerPlayer> action) {
        List<CompletableFuture<Void>> running = new ArrayList<>();
        steps.add(new Step(what, SERVER_TIMEOUT, () -> {
            if (running.isEmpty()) running.add(submit(action));
            if (!running.getFirst().isDone()) return false;
            running.getFirst().join();
            return true;
        }));
    }

    private CompletableFuture<Void> submit(Consumer<ServerPlayer> action) {
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server == null) throw new AssertionError("the test world is closed");
        return server.submit(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    void config(Consumer<MidnightThoughtsConfig> change) {
        server("change the config on the server", player -> {
            change.accept(MidnightThoughtsConfig.getInstance());
            MTServer.syncConfig(player.server);
        });
        idle(REACTION);
    }

    MidnightThoughtsConfig savedConfig() {
        try {
            return MidnightThoughtsConfig.fromJson(
                    Files.readString(MidnightThoughtsConfig.getConfigDir().resolve("midnightthoughts.json")));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    void hold(KeyMapping key) {
        then(() -> held.add(key));
    }

    void releaseKeys() {
        for (KeyMapping key : held) key.setDown(false);
        held.clear();
    }

    void openMenu() {
        then(() -> minecraft.setScreen(new MidnightThoughtsConfigScreen(minecraft.screen)));
        idle(REACTION);
    }

    void openTab(String tab) {
        press(MENU + tab);
        idle(MENU_TRANSITION);
    }

    void openEditor(int index) {
        press(MENU + "open", index);
        idle(MENU_TRANSITION);
    }

    void back() {
        press("gui.back");
        idle(MENU_TRANSITION);
    }

    void press(String key) {
        press(key, 0);
    }

    private void press(String key, int index) {
        onWidget("press " + key, key, index, widget -> ScreenWidgets.click(screen(), widget, 0.5));
    }

    void slideToEnd(String key) {
        onWidget("move the slider " + key, key, 0, widget -> ScreenWidgets.click(screen(), widget, 0.99));
    }

    void type(String key, String text) {
        onWidget("type into " + key, key, 0, widget -> {
            ScreenWidgets.click(screen(), widget, 0.5);
            if (widget instanceof EditBox field) field.setValue("");
            for (char letter : text.toCharArray()) screen().charTyped(letter, 0);
        });
        idle(REACTION);
    }

    private void onWidget(String what, String key, int index, Consumer<AbstractWidget> action) {
        waitFor(what, PRESS_TIMEOUT, () -> {
            if (minecraft.screen == null) return false;
            Optional<AbstractWidget> widget = ScreenWidgets.find(minecraft.screen, text(key), index).filter(found -> found.active);
            widget.ifPresent(action);
            return widget.isPresent();
        });
        idle(2);
    }

    AbstractWidget widget(String key) {
        return ScreenWidgets.find(screen(), text(key), 0)
                .orElseThrow(() -> new AssertionError("the screen has no " + key));
    }

    void checkOption(String option, boolean available) {
        check("the option " + option + " should be " + (available ? "available" : "switched off"),
                () -> ScreenWidgets.find(screen(), text(OPTION + option), 0).isPresent() == available);
    }

    static String text(String key) {
        return Component.translatable(key).getString();
    }

    void key(KeyMapping key) {
        then(() -> screen().keyPressed(key.getDefaultKey().getValue(), 0, 0));
        idle(REACTION);
    }

    int largestScale() {
        return minecraft.getWindow().calculateScale(0, minecraft.isEnforceUnicode());
    }

    void scale(int scale) {
        then(() -> setScale(scale));
        idle(REACTION);
    }

    void setScale(int scale) {
        minecraft.options.guiScale().set(scale);
        minecraft.resizeDisplay();
    }

    void language(String code) {
        then(() -> setLanguage(code));
        idle(REACTION);
    }

    void setLanguage(String code) {
        minecraft.getLanguageManager().setSelected(code);
        minecraft.getLanguageManager().onResourceManagerReload(minecraft.getResourceManager());
        LanguageWatch.install();
        minecraft.resizeDisplay();
    }

    void lookThrough(String where) {
        then(() -> ScreenWidgets.scrollToTop(screen()));
        idle(2);
        then(() -> picture(where));
        String[] last = {""};
        waitFor("look through " + where, LOOK_THROUGH_TIMEOUT, () -> {
            ScreenWidgets.layoutProblem(screen()).ifPresent(problem -> {
                picture(where + "-problem");
                throw new AssertionError(where + ": " + problem);
            });
            String now = ScreenWidgets.positions(screen());
            if (now.equals(last[0])) return true;
            last[0] = now;
            ScreenWidgets.scroll(screen(), -LOOK_THROUGH_STEP);
            return false;
        });
    }

    List<Picture> keep(Supplier<Picture> taken) {
        List<Picture> kept = new ArrayList<>();
        then(() -> kept.add(taken.get()));
        return kept;
    }

    Picture picture(String name) {
        return Picture.take(minecraft, pictures.resolve(name + ".png"));
    }

    void checkChanged(String what, Picture before, Picture after, Picture.Area area, boolean expected) {
        int changed = before.changed(after, area);
        note(what + ": " + changed + " changed pixels");
        if (expected && changed <= Picture.NOISE_PIXELS) {
            throw new AssertionError(what + ": nothing changed on the screen (" + changed + " pixels)");
        }
        if (!expected && changed > Picture.NOISE_PIXELS) {
            throw new AssertionError(what + ": the screen should have stayed the same, but " + changed + " pixels changed");
        }
    }
}
