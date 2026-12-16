package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record RequestComfortPacket(BlockPos pos) implements MTPacket {
    public static final Type<RequestComfortPacket> TYPE = MTPacket.type("request_comfort");
    public static final StreamCodec<FriendlyByteBuf, RequestComfortPacket> CODEC = MTPacket.codec(RequestComfortPacket::read);

    public static RequestComfortPacket read(FriendlyByteBuf buf) {
        return new RequestComfortPacket(buf.readBlockPos());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
    }

    @Override
    public @NotNull Type<RequestComfortPacket> type() {
        return TYPE;
    }
}
