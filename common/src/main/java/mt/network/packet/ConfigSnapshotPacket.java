package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;

public record ConfigSnapshotPacket(int revision, boolean canEdit, boolean tooLarge, String data) implements MTPacket {
    public static final Type<ConfigSnapshotPacket> TYPE = MTPacket.type("config_snapshot");
    public static final StreamCodec<FriendlyByteBuf, ConfigSnapshotPacket> CODEC = MTPacket.codec(ConfigSnapshotPacket::read);
    public static final int MAX_DATA_LENGTH = 1000000;

    public ConfigSnapshotPacket(int revision, boolean canEdit, String data) {
        this(revision, canEdit, false, data);
    }

    public static ConfigSnapshotPacket tooLarge(int revision, boolean canEdit, String settings) {
        return new ConfigSnapshotPacket(revision, canEdit, true, settings);
    }

    public static boolean fits(String data) {
        return data.getBytes(StandardCharsets.UTF_8).length <= MAX_DATA_LENGTH;
    }

    public static ConfigSnapshotPacket read(FriendlyByteBuf buf) {
        return new ConfigSnapshotPacket(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(MAX_DATA_LENGTH));
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(revision);
        buf.writeBoolean(canEdit);
        buf.writeBoolean(tooLarge);
        buf.writeUtf(data, MAX_DATA_LENGTH);
    }

    @Override
    public @NotNull Type<ConfigSnapshotPacket> type() {
        return TYPE;
    }
}
