package mt.network;

import mt.MTConstants;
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
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

public class NetworkHandler {

    private NetworkHandler() {}

    public static void registerPackets() {
        ServerLoginConnectionEvents.QUERY_START.register(
                (handler, server, sender, synchronizer) -> sender.sendPacket(Handshake.ID, PacketByteBufs.empty()));
        ServerLoginNetworking.registerGlobalReceiver(Handshake.ID,
                (server, handler, understood, buf, synchronizer, responseSender) -> Handshake.rejection(understood, buf, modVersion())
                        .ifPresent(handler::disconnect));

        PayloadTypeRegistry.playS2C().register(DailySummaryPacket.TYPE, DailySummaryPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SleepingPlayersPacket.TYPE, SleepingPlayersPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(PlayerSleepStatePacket.TYPE, PlayerSleepStatePacket.CODEC);
        PayloadTypeRegistry.playS2C().register(UserContentPacket.TYPE, UserContentPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncAchievementsPacket.TYPE, SyncAchievementsPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SyncConfigPacket.TYPE, SyncConfigPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(MoonPhasePacket.TYPE, MoonPhasePacket.CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigSnapshotPacket.TYPE, ConfigSnapshotPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SaveConfigResultPacket.TYPE, SaveConfigResultPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(ComfortInfoPacket.TYPE, ComfortInfoPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(ConfigRevisionPacket.TYPE, ConfigRevisionPacket.CODEC);

        PayloadTypeRegistry.playC2S().register(RequestMoonPhasePacket.TYPE, RequestMoonPhasePacket.CODEC);
        PayloadTypeRegistry.playC2S().register(RequestConfigSnapshotPacket.TYPE, RequestConfigSnapshotPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(EditorUploadPacket.TYPE, EditorUploadPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(RequestComfortPacket.TYPE, RequestComfortPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RequestMoonPhasePacket.TYPE, (packet, context) -> MTServer.sendMoonPhase(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(RequestConfigSnapshotPacket.TYPE,
                (packet, context) -> ConfigEditing.requestSnapshot(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(EditorUploadPacket.TYPE, (packet, context) -> ConfigEditing.receive(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(RequestComfortPacket.TYPE, (packet, context) -> MTServer.inspectComfort(context.player(), packet));
    }

    public static String modVersion() {
        return FabricLoader.getInstance().getModContainer(MTConstants.MOD_ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }
}
