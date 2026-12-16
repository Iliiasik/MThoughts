package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record SaveConfigResultPacket(Status status, int revision) implements MTPacket {
    public static final Type<SaveConfigResultPacket> TYPE = MTPacket.type("save_config_result");
    public static final StreamCodec<FriendlyByteBuf, SaveConfigResultPacket> CODEC = MTPacket.codec(SaveConfigResultPacket::read);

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
    public @NotNull Type<SaveConfigResultPacket> type() {
        return TYPE;
    }
}
