package mt.network;

import mt.MTConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.function.Function;

public interface MTPacket extends CustomPacketPayload {
    void write(FriendlyByteBuf buf);

    static <T extends MTPacket> Type<T> type(String path) {
        return new Type<>(MTConstants.id(path));
    }

    static <T extends MTPacket> StreamCodec<FriendlyByteBuf, T> codec(Function<FriendlyByteBuf, T> reader) {
        return StreamCodec.of((buf, packet) -> packet.write(buf), reader::apply);
    }
}
