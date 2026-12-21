package mt.server;

import mt.MTConstants;
import mt.common.EditorData;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ConfigRevisionPacket;
import mt.network.packet.ConfigSnapshotPacket;
import mt.network.packet.EditorUploadPacket;
import mt.network.packet.SaveConfigResultPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.platform.MTNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import org.slf4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ConfigEditing {

    private static final Logger LOGGER = MTConstants.LOGGER;
    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final int SNAPSHOT_GAP_TICKS = 20;
    private static final SnapshotThrottle SNAPSHOTS = new SnapshotThrottle(SNAPSHOT_GAP_TICKS);

    private static int revision;

    private ConfigEditing() {}

    public static int revision() {
        return revision;
    }

    public static void changed(MinecraftServer server) {
        revision++;
        MTNetwork.sendToAll(server, new ConfigRevisionPacket(revision));
    }

    @SuppressWarnings("resource")
    public static boolean canEdit(ServerPlayer player) {
        return player.level().getServer().isSingleplayerOwner(player.nameAndId()) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static EditorData snapshot() {
        EditorData data = new EditorData();
        data.config = MidnightThoughtsConfig.getInstance();
        data.slides = UserContentInitializer.readAll();
        data.achievements = AchievementLoader.load();
        return data;
    }

    public static void sendSnapshot(ServerPlayer player) {
        EditorData data = snapshot();
        String json = data.toJson();
        if (ConfigSnapshotPacket.fits(json)) {
            MTNetwork.sendToPlayer(player, new ConfigSnapshotPacket(revision, canEdit(player), json));
            return;
        }
        LOGGER.warn("The Midnight Thoughts slides and achievements are too large to edit in game, "
                + "trim the files in config/midnightthoughts");
        EditorData settings = new EditorData();
        settings.config = data.config;
        MTNetwork.sendToPlayer(player, ConfigSnapshotPacket.tooLarge(revision, canEdit(player), settings.toJson()));
    }

    @SuppressWarnings("resource")
    public static void requestSnapshot(ServerPlayer player) {
        if (player.level().getServer().isSingleplayerOwner(player.nameAndId())
                || SNAPSHOTS.request(player.getUUID(), player.level().getServer().getTickCount())) {
            sendSnapshot(player);
        }
    }

    public static void tick(MinecraftServer server) {
        for (UUID id : SNAPSHOTS.due(server.getTickCount())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) sendSnapshot(player);
        }
    }

    public static void forget(UUID player) {
        UPLOADS.remove(player);
        SNAPSHOTS.forget(player);
    }

    public static void receive(ServerPlayer player, EditorUploadPacket packet) {
        UUID id = player.getUUID();
        if (packet.index() == 0) {
            UPLOADS.remove(id);
            if (!canEdit(player)) {
                LOGGER.warn("{} tried to upload Midnight Thoughts editor data without permission",
                        player.getGameProfile().name());
                respond(player, SaveConfigResultPacket.Status.DENIED);
                return;
            }
            if (packet.total() < 1 || packet.total() > EditorUploadPacket.MAX_CHUNKS) {
                respond(player, SaveConfigResultPacket.Status.INVALID);
                return;
            }
            UPLOADS.put(id, new Upload(packet.upload(), packet.total(), packet.baseRevision(), packet.force()));
        }
        Upload upload = UPLOADS.get(id);
        if (upload == null || upload.id != packet.upload() || upload.received != packet.index()) return;
        upload.bytes.writeBytes(packet.data());
        upload.received++;
        if (upload.received < upload.total) return;
        UPLOADS.remove(id);
        String json = upload.bytes.toString(StandardCharsets.UTF_8);
        respond(player, apply(player, upload.baseRevision, upload.force, EditorData.fromJson(json)));
    }

    private static void respond(ServerPlayer player, SaveConfigResultPacket.Status status) {
        MTNetwork.sendToPlayer(player, new SaveConfigResultPacket(status, revision));
    }

    @SuppressWarnings("resource")
    public static SaveConfigResultPacket.Status apply(ServerPlayer player, int baseRevision, boolean force, EditorData data) {
        String name = player.getGameProfile().name();
        if (!canEdit(player)) {
            LOGGER.warn("{} tried to change the Midnight Thoughts config without permission", name);
            return SaveConfigResultPacket.Status.DENIED;
        }
        if (!force && baseRevision != revision) return SaveConfigResultPacket.Status.CONFLICT;
        if (data == null) {
            LOGGER.warn("{} sent Midnight Thoughts editor data that could not be read", name);
            return SaveConfigResultPacket.Status.INVALID;
        }
        MinecraftServer server = player.level().getServer();
        try {
            if (data.slides != null) {
                UserContentInitializer.writeAll(data.slides);
                MTNetwork.sendToAll(server, UserContentInitializer.buildPacket());
            }
            if (data.achievements != null) {
                AchievementLoader.save(data.achievements);
                MTNetwork.sendToAll(server, new SyncAchievementsPacket(AchievementLoader.load()));
            }
        } catch (IOException exception) {
            LOGGER.error("Failed to save Midnight Thoughts content from the editor: {}", exception.getMessage());
            return SaveConfigResultPacket.Status.INVALID;
        }
        if (data.config != null) {
            if (!server.isSingleplayerOwner(player.nameAndId())) {
                data.config.getUi().copyPersonal(MidnightThoughtsConfig.getInstance().getUi());
            }
            if (data.backup) MidnightThoughtsConfig.backupCurrent();
            MidnightThoughtsConfig.applyEdited(data.config);
            MTServer.syncConfig(server);
        } else {
            changed(server);
        }
        LOGGER.info("{} changed the Midnight Thoughts settings in game", name);
        return SaveConfigResultPacket.Status.SAVED;
    }

    private static final class Upload {
        private final int id;
        private final int total;
        private final int baseRevision;
        private final boolean force;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private int received;

        private Upload(int id, int total, int baseRevision, boolean force) {
            this.id = id;
            this.total = total;
            this.baseRevision = baseRevision;
            this.force = force;
        }
    }
}
