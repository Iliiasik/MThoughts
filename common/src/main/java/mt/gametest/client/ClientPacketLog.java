package mt.gametest.client;

import mt.network.MTPacket;
import mt.network.packet.RequestComfortPacket;
import mt.platform.MTClientNetwork;

import java.util.ArrayList;
import java.util.List;

final class ClientPacketLog implements MTClientNetwork.Bridge {
    private static final List<MTPacket> SENT = new ArrayList<>();

    private final MTClientNetwork.Bridge game;

    private ClientPacketLog(MTClientNetwork.Bridge game) {
        this.game = game;
    }

    static void install() {
        MTClientNetwork.setBridge(new ClientPacketLog((MTClientNetwork.Bridge) Internals.read(MTClientNetwork.class, null, "bridge")));
    }

    static void clear() {
        SENT.clear();
    }

    static long comfortRequests() {
        return SENT.stream().filter(RequestComfortPacket.class::isInstance).count();
    }

    @Override
    public void sendToServer(MTPacket packet) {
        SENT.add(packet);
        game.sendToServer(packet);
    }
}
