package mt.gametest.client;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;

final class LanguageWatch extends Language {
    private static final Set<String> MISSING = new ConcurrentSkipListSet<>();

    private final Language game;

    private LanguageWatch(Language game) {
        this.game = game;
    }

    static void install() {
        if (!(Language.getInstance() instanceof LanguageWatch)) Language.inject(new LanguageWatch(Language.getInstance()));
    }

    static Set<String> takeMissing() {
        Set<String> missing = new TreeSet<>(MISSING);
        MISSING.clear();
        return missing;
    }

    @Override
    public @NotNull String getOrDefault(@NotNull String key, @NotNull String fallback) {
        if (key.equals(fallback) && isOurs(key) && !game.has(key)) MISSING.add(key);
        return game.getOrDefault(key, fallback);
    }

    private static boolean isOurs(String key) {
        return key.contains("midnightthoughts") || key.startsWith("desc.");
    }

    @Override
    public boolean has(@NotNull String key) {
        return game.has(key);
    }

    @Override
    public boolean isDefaultRightToLeft() {
        return game.isDefaultRightToLeft();
    }

    @Override
    public @NotNull FormattedCharSequence getVisualOrder(@NotNull FormattedText text) {
        return game.getVisualOrder(text);
    }
}
