package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record SaveConfigResultPacket(Status status, int revision) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("save_config_result");

    public enum Status { SAVED, DENIED, CONFLICT, INVALID }

    public static SaveConfigResultPacket read(FriendlyByteBuf buf) {
        return new SaveConfigResultPacket(buf.readEnum(Status.class), buf.readVarInt());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(status);
        buf.writeVarInt(revision);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
