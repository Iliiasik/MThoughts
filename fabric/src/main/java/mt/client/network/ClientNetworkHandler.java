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
import net.minecraft.resources.ResourceLocation;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ClientNetworkHandler {

    private ClientNetworkHandler() {}

    public static void register() {
        MTClientNetwork.setServerCheck(() -> ClientPlayNetworking.canSend(RequestConfigSnapshotPacket.ID));
        ClientLoginNetworking.registerGlobalReceiver(Handshake.ID, (client, handler, buf, listenerAdder) -> {
            FriendlyByteBuf reply = PacketByteBufs.create();
            Handshake.writeReply(reply, NetworkHandler.modVersion());
            return CompletableFuture.completedFuture(reply);
        });
        receive(DailySummaryPacket.ID, DailySummaryPacket::read, ClientPacketHandlers::handleDailySummary);
        receive(PlayerSleepStatePacket.ID, PlayerSleepStatePacket::read, ClientPacketHandlers::handleSleepState);
        receive(SleepingPlayersPacket.ID, SleepingPlayersPacket::read, ClientPacketHandlers::handleSleepingPlayers);
        receive(UserContentPacket.ID, UserContentPacket::read, ClientPacketHandlers::handleUserContent);
        receive(SyncAchievementsPacket.ID, SyncAchievementsPacket::read, ClientPacketHandlers::handleSyncAchievements);
        receive(SyncConfigPacket.ID, SyncConfigPacket::read, ClientPacketHandlers::handleSyncConfig);
        receive(MoonPhasePacket.ID, MoonPhasePacket::read, ClientPacketHandlers::handleMoonPhase);
        receive(ConfigSnapshotPacket.ID, ConfigSnapshotPacket::read, ClientPacketHandlers::handleConfigSnapshot);
        receive(SaveConfigResultPacket.ID, SaveConfigResultPacket::read, ClientPacketHandlers::handleSaveConfigResult);
        receive(ComfortInfoPacket.ID, ComfortInfoPacket::read, ClientPacketHandlers::handleComfortInfo);
        receive(ConfigRevisionPacket.ID, ConfigRevisionPacket::read, ClientPacketHandlers::handleConfigRevision);

        MTClientNetwork.setBridge(ClientNetworkHandler::sendToServer);
    }

    private static void sendToServer(MTPacket packet) {
        ClientPlayNetworking.send(packet.id(), NetworkHandler.encode(packet));
    }

    private static <T extends MTPacket> void receive(ResourceLocation id, Function<FriendlyByteBuf, T> reader,
            Consumer<T> handler) {
        ClientPlayNetworking.registerGlobalReceiver(id, (client, listener, buf, responseSender) -> {
            T packet = reader.apply(buf);
            client.execute(() -> handler.accept(packet));
        });
    }
}
