package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record EditorUploadPacket(int upload, int index, int total, int baseRevision, boolean force, byte[] data)
        implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("editor_upload");
    public static final int CHUNK_BYTES = 30000;
    public static final int MAX_CHUNKS = (ConfigSnapshotPacket.MAX_DATA_LENGTH + CHUNK_BYTES - 1) / CHUNK_BYTES;

    public static EditorUploadPacket read(FriendlyByteBuf buf) {
        return new EditorUploadPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readByteArray(CHUNK_BYTES));
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(upload);
        buf.writeVarInt(index);
        buf.writeVarInt(total);
        buf.writeVarInt(baseRevision);
        buf.writeBoolean(force);
        buf.writeByteArray(data);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
