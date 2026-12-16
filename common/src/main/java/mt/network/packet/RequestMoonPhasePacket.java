package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record RequestMoonPhasePacket() implements MTPacket {
    public static final Type<RequestMoonPhasePacket> TYPE = MTPacket.type("request_moon_phase");
    public static final StreamCodec<FriendlyByteBuf, RequestMoonPhasePacket> CODEC = MTPacket.codec(buf -> new RequestMoonPhasePacket());

    @Override
    public void write(FriendlyByteBuf buf) {
    }

    @Override
    public @NotNull Type<RequestMoonPhasePacket> type() {
        return TYPE;
    }
}
