package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record RequestConfigSnapshotPacket() implements MTPacket {
    public static final Type<RequestConfigSnapshotPacket> TYPE = MTPacket.type("request_config_snapshot");
    public static final StreamCodec<FriendlyByteBuf, RequestConfigSnapshotPacket> CODEC = MTPacket.codec(buf -> new RequestConfigSnapshotPacket());

    @Override
    public void write(FriendlyByteBuf buf) {
    }

    @Override
    public @NotNull Type<RequestConfigSnapshotPacket> type() {
        return TYPE;
    }
}
