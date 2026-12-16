package mt.client.network;

import mt.network.Handshake;
import mt.network.MTPacket;
import mt.network.NetworkHandler;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.ConfigRevisionPacket;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.DailySummaryPacket;
import mt.network.packet.MoonPhasePacket;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.RequestConfigSnapshotPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.network.packet.SleepingPlayersPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.network.packet.UserContentPacket;
import mt.platform.MTClientNetwork;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class ClientNetworkHandler {

    private ClientNetworkHandler() {}

    public static void register() {
        MTClientNetwork.setServerCheck(() -> ClientPlayNetworking.canSend(RequestConfigSnapshotPacket.TYPE));
        ClientLoginNetworking.registerGlobalReceiver(Handshake.ID, (client, handler, buf, listenerAdder) -> {
            FriendlyByteBuf reply = PacketByteBufs.create();
            Handshake.writeReply(reply, NetworkHandler.modVersion());
            return CompletableFuture.completedFuture(reply);
        });
        receive(DailySummaryPacket.TYPE, ClientPacketHandlers::handleDailySummary);
        receive(PlayerSleepStatePacket.TYPE, ClientPacketHandlers::handleSleepState);
        receive(SleepingPlayersPacket.TYPE, ClientPacketHandlers::handleSleepingPlayers);
        receive(UserContentPacket.TYPE, ClientPacketHandlers::handleUserContent);
        receive(SyncAchievementsPacket.TYPE, ClientPacketHandlers::handleSyncAchievements);
        receive(SyncConfigPacket.TYPE, ClientPacketHandlers::handleSyncConfig);
        receive(MoonPhasePacket.TYPE, ClientPacketHandlers::handleMoonPhase);
        receive(ConfigSnapshotPacket.TYPE, ClientPacketHandlers::handleConfigSnapshot);
        receive(SaveConfigResultPacket.TYPE, ClientPacketHandlers::handleSaveConfigResult);
        receive(ComfortInfoPacket.TYPE, ClientPacketHandlers::handleComfortInfo);
        receive(ConfigRevisionPacket.TYPE, ClientPacketHandlers::handleConfigRevision);

        MTClientNetwork.setBridge(ClientPlayNetworking::send);
    }

    @SuppressWarnings("resource")
    private static <T extends MTPacket> void receive(CustomPacketPayload.Type<T> type, Consumer<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(type, (packet, context) -> context.client().execute(() -> handler.accept(packet)));
    }
}
