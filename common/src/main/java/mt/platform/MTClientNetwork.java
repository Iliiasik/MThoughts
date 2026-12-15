package mt.platform;

import mt.network.MTPacket;

import java.util.function.BooleanSupplier;

public final class MTClientNetwork {

    public interface Bridge {
        void sendToServer(MTPacket packet);
    }

    private static Bridge bridge = packet -> {};
    private static BooleanSupplier serverHasMod = () -> true;

    private MTClientNetwork() {}

    public static void setBridge(Bridge value) {
        bridge = value;
    }

    public static void setServerCheck(BooleanSupplier check) {
        serverHasMod = check;
    }

    public static void sendToServer(MTPacket packet) {
        bridge.sendToServer(packet);
    }

    public static boolean serverHasMod() {
        return serverHasMod.getAsBoolean();
    }
}
