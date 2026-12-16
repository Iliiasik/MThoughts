package mt.platform;

public final class MTPlatform {

    @FunctionalInterface
    public interface Bridge {
        boolean isModLoaded(String modId);
    }

    private static Bridge bridge = modId -> false;

    private MTPlatform() {}

    public static void setBridge(Bridge value) {
        bridge = value;
    }

    public static boolean isModMissing(String modId) {
        return !bridge.isModLoaded(modId);
    }
}
