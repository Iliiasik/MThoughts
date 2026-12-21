package mt.network;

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
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;

public class NetworkHandler {

    private NetworkHandler() {}

    public static void registerPackets(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(Handshake.PROTOCOL);

        toServer(registrar, RequestMoonPhasePacket.TYPE, RequestMoonPhasePacket.CODEC, (player, _) -> MTServer.sendMoonPhase(player));
        toServer(registrar, RequestConfigSnapshotPacket.TYPE, RequestConfigSnapshotPacket.CODEC,
                (player, _) -> ConfigEditing.requestSnapshot(player));
        toServer(registrar, EditorUploadPacket.TYPE, EditorUploadPacket.CODEC, ConfigEditing::receive);
        toServer(registrar, RequestComfortPacket.TYPE, RequestComfortPacket.CODEC, MTServer::inspectComfort);

        registrar.playToClient(DailySummaryPacket.TYPE, DailySummaryPacket.CODEC);
        registrar.playToClient(SleepingPlayersPacket.TYPE, SleepingPlayersPacket.CODEC);
        registrar.playToClient(PlayerSleepStatePacket.TYPE, PlayerSleepStatePacket.CODEC);
        registrar.playToClient(UserContentPacket.TYPE, UserContentPacket.CODEC);
        registrar.playToClient(SyncAchievementsPacket.TYPE, SyncAchievementsPacket.CODEC);
        registrar.playToClient(SyncConfigPacket.TYPE, SyncConfigPacket.CODEC);
        registrar.playToClient(MoonPhasePacket.TYPE, MoonPhasePacket.CODEC);
        registrar.playToClient(ConfigSnapshotPacket.TYPE, ConfigSnapshotPacket.CODEC);
        registrar.playToClient(SaveConfigResultPacket.TYPE, SaveConfigResultPacket.CODEC);
        registrar.playToClient(ComfortInfoPacket.TYPE, ComfortInfoPacket.CODEC);
        registrar.playToClient(ConfigRevisionPacket.TYPE, ConfigRevisionPacket.CODEC);
    }

    private static <T extends CustomPacketPayload> void toServer(PayloadRegistrar registrar, CustomPacketPayload.Type<T> type,
            StreamCodec<? super FriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler) {
        registrar.playToServer(type, codec, (packet, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) ctx.enqueueWork(() -> handler.accept(player, packet));
        });
    }
}
