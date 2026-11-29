package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record ConfigSnapshotPacket(int revision, boolean canEdit, String data) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("config_snapshot");
    public static final int MAX_DATA_LENGTH = 1000000;

    public static ConfigSnapshotPacket read(FriendlyByteBuf buf) {
        return new ConfigSnapshotPacket(buf.readVarInt(), buf.readBoolean(), buf.readUtf(MAX_DATA_LENGTH));
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(revision);
        buf.writeBoolean(canEdit);
        buf.writeUtf(data, MAX_DATA_LENGTH);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
