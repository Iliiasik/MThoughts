package mt.network;

import io.netty.buffer.Unpooled;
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
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;

public class NetworkHandler {

    private NetworkHandler() {}

    public static void registerPackets() {
        ServerLoginConnectionEvents.QUERY_START.register(
                (_, _, sender, _) -> sender.sendPacket(Handshake.ID, new FriendlyByteBuf(Unpooled.EMPTY_BUFFER)));
        ServerLoginNetworking.registerGlobalReceiver(Handshake.ID,
                (_, handler, understood, buf, _, _) -> Handshake.rejection(understood, buf, modVersion())
                        .ifPresent(handler::disconnect));

        PayloadTypeRegistry.clientboundPlay().register(DailySummaryPacket.TYPE, DailySummaryPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SleepingPlayersPacket.TYPE, SleepingPlayersPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerSleepStatePacket.TYPE, PlayerSleepStatePacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(UserContentPacket.TYPE, UserContentPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncAchievementsPacket.TYPE, SyncAchievementsPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SyncConfigPacket.TYPE, SyncConfigPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MoonPhasePacket.TYPE, MoonPhasePacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ConfigSnapshotPacket.TYPE, ConfigSnapshotPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SaveConfigResultPacket.TYPE, SaveConfigResultPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ComfortInfoPacket.TYPE, ComfortInfoPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ConfigRevisionPacket.TYPE, ConfigRevisionPacket.CODEC);

        PayloadTypeRegistry.serverboundPlay().register(RequestMoonPhasePacket.TYPE, RequestMoonPhasePacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RequestConfigSnapshotPacket.TYPE, RequestConfigSnapshotPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EditorUploadPacket.TYPE, EditorUploadPacket.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RequestComfortPacket.TYPE, RequestComfortPacket.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RequestMoonPhasePacket.TYPE, (_, context) -> MTServer.sendMoonPhase(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(RequestConfigSnapshotPacket.TYPE,
                (_, context) -> ConfigEditing.requestSnapshot(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(EditorUploadPacket.TYPE, (packet, context) -> ConfigEditing.receive(context.player(), packet));
        ServerPlayNetworking.registerGlobalReceiver(RequestComfortPacket.TYPE, (packet, context) -> MTServer.inspectComfort(context.player(), packet));
    }

    public static String modVersion() {
        return FabricLoader.getInstance().getModContainer(MTConstants.MOD_ID)
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
    }
}
