package mt.network;

import mt.client.network.ClientPacketHandlers;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.ConfigRevisionPacket;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.DailySummaryPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.MoonPhasePacket;
import mt.network.packet.PlayerSleepStatePacket;
import mt.network.packet.RequestComfortPacket;
import mt.network.packet.RequestConfigSnapshotPacket;
import mt.network.packet.RequestMoonPhasePacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.network.packet.SleepingPlayersPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.network.packet.SyncConfigPacket;
import mt.network.packet.UserContentPacket;
import mt.server.ConfigEditing;
import mt.server.MTServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class NetworkHandler {

    private NetworkHandler() {}

    public static void registerPackets(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(Handshake.PROTOCOL);

        toServer(registrar, RequestMoonPhasePacket.TYPE, RequestMoonPhasePacket.CODEC, (player, packet) -> MTServer.sendMoonPhase(player));
        toServer(registrar, RequestConfigSnapshotPacket.TYPE, RequestConfigSnapshotPacket.CODEC,
                (player, packet) -> ConfigEditing.requestSnapshot(player));
        toServer(registrar, EditorUploadPacket.TYPE, EditorUploadPacket.CODEC, ConfigEditing::receive);
        toServer(registrar, RequestComfortPacket.TYPE, RequestComfortPacket.CODEC, MTServer::inspectComfort);

        if (FMLEnvironment.dist.isClient()) {
            toClient(registrar, DailySummaryPacket.TYPE, DailySummaryPacket.CODEC, ClientPacketHandlers::handleDailySummary);
            toClient(registrar, SleepingPlayersPacket.TYPE, SleepingPlayersPacket.CODEC, ClientPacketHandlers::handleSleepingPlayers);
            toClient(registrar, PlayerSleepStatePacket.TYPE, PlayerSleepStatePacket.CODEC, ClientPacketHandlers::handleSleepState);
            toClient(registrar, UserContentPacket.TYPE, UserContentPacket.CODEC, ClientPacketHandlers::handleUserContent);
            toClient(registrar, SyncAchievementsPacket.TYPE, SyncAchievementsPacket.CODEC, ClientPacketHandlers::handleSyncAchievements);
            toClient(registrar, SyncConfigPacket.TYPE, SyncConfigPacket.CODEC, ClientPacketHandlers::handleSyncConfig);
            toClient(registrar, MoonPhasePacket.TYPE, MoonPhasePacket.CODEC, ClientPacketHandlers::handleMoonPhase);
            toClient(registrar, ConfigSnapshotPacket.TYPE, ConfigSnapshotPacket.CODEC, ClientPacketHandlers::handleConfigSnapshot);
            toClient(registrar, SaveConfigResultPacket.TYPE, SaveConfigResultPacket.CODEC, ClientPacketHandlers::handleSaveConfigResult);
            toClient(registrar, ComfortInfoPacket.TYPE, ComfortInfoPacket.CODEC, ClientPacketHandlers::handleComfortInfo);
            toClient(registrar, ConfigRevisionPacket.TYPE, ConfigRevisionPacket.CODEC, ClientPacketHandlers::handleConfigRevision);
        } else {
            toClient(registrar, DailySummaryPacket.TYPE, DailySummaryPacket.CODEC, packet -> {});
            toClient(registrar, SleepingPlayersPacket.TYPE, SleepingPlayersPacket.CODEC, packet -> {});
            toClient(registrar, PlayerSleepStatePacket.TYPE, PlayerSleepStatePacket.CODEC, packet -> {});
            toClient(registrar, UserContentPacket.TYPE, UserContentPacket.CODEC, packet -> {});
            toClient(registrar, SyncAchievementsPacket.TYPE, SyncAchievementsPacket.CODEC, packet -> {});
            toClient(registrar, SyncConfigPacket.TYPE, SyncConfigPacket.CODEC, packet -> {});
            toClient(registrar, MoonPhasePacket.TYPE, MoonPhasePacket.CODEC, packet -> {});
            toClient(registrar, ConfigSnapshotPacket.TYPE, ConfigSnapshotPacket.CODEC, packet -> {});
            toClient(registrar, SaveConfigResultPacket.TYPE, SaveConfigResultPacket.CODEC, packet -> {});
            toClient(registrar, ComfortInfoPacket.TYPE, ComfortInfoPacket.CODEC, packet -> {});
            toClient(registrar, ConfigRevisionPacket.TYPE, ConfigRevisionPacket.CODEC, packet -> {});
        }
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super FriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler) {
        registrar.playToServer(type, codec, (packet, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) ctx.enqueueWork(() -> handler.accept(player, packet));
        });
    }

    private static <T extends CustomPacketPayload> void toClient(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super FriendlyByteBuf, T> codec, Consumer<T> handler) {
        registrar.playToClient(type, codec, (packet, ctx) -> ctx.enqueueWork(() -> handler.accept(packet)));
    }
}
