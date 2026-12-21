package mt.platform;

import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

public final class MTPlatform {

    @FunctionalInterface
    public interface Bridge {
        boolean isModLoaded(String modId);
    }

    private static Bridge bridge = _ -> false;
    private static Consumer<ServerPlayer> legacyCleaner = _ -> {};

    private MTPlatform() {}

    public static void setBridge(Bridge value) {
        bridge = value;
    }

    public static void setLegacyCleaner(Consumer<ServerPlayer> value) {
        legacyCleaner = value;
    }

    public static void clearLegacyData(ServerPlayer player) {
        legacyCleaner.accept(player);
    }

    public static boolean isModMissing(String modId) {
        return !bridge.isModLoaded(modId);
    }
}
