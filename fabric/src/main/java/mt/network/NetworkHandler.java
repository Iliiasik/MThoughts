package mt.network;

import mt.MTConstants;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.RequestComfortPacket;
import mt.network.packet.RequestConfigSnapshotPacket;
import mt.network.packet.RequestMoonPhasePacket;
import mt.server.ConfigEditing;
import mt.server.MTServer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public class NetworkHandler {

    private NetworkHandler() {}

    public static void registerPackets() {
        ServerLoginConnectionEvents.QUERY_START.register(
                (handler, server, sender, synchronizer) -> sender.sendPacket(Handshake.ID, PacketByteBufs.empty()));
        ServerLoginNetworking.registerGlobalReceiver(Handshake.ID,
                (server, handler, understood, buf, synchronizer, responseSender) -> Handshake.rejection(understood, buf, modVersion())
                        .ifPresent(handler::disconnect));
        ServerPlayNetworking.registerGlobalReceiver(RequestMoonPhasePacket.ID,
                (server, player, handler, buf, responseSender) -> server.execute(() -> MTServer.sendMoonPhase(player)));
        ServerPlayNetworking.registerGlobalReceiver(RequestConfigSnapshotPacket.ID,
                (server, player, handler, buf, responseSender) -> server.execute(() -> ConfigEditing.requestSnapshot(player)));
        ServerPlayNetworking.registerGlobalReceiver(EditorUploadPacket.ID, (server, player, handler, buf, responseSender) -> {
            EditorUploadPacket packet = EditorUploadPacket.read(buf);
            server.execute(() -> ConfigEditing.receive(player, packet));
        });
        ServerPlayNetworking.registerGlobalReceiver(RequestComfortPacket.ID, (server, player, handler, buf, responseSender) -> {
            RequestComfortPacket packet = RequestComfortPacket.read(buf);
            server.execute(() -> MTServer.inspectComfort(player, packet));
        });
    }

    public static String modVersion() {
        return FabricLoader.getInstance().getModContainer(MTConstants.MOD_ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    public static void sendToPlayer(ServerPlayer player, MTPacket packet) {
        ServerPlayNetworking.send(player, packet.id(), encode(packet));
    }

    public static FriendlyByteBuf encode(MTPacket packet) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        packet.write(buf);
        return buf;
    }
}
