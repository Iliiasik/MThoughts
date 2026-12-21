package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record ConfigRevisionPacket(int revision) implements MTPacket {
    public static final Type<ConfigRevisionPacket> TYPE = MTPacket.type("config_revision");
    public static final StreamCodec<FriendlyByteBuf, ConfigRevisionPacket> CODEC = MTPacket.codec(ConfigRevisionPacket::read);

    public static ConfigRevisionPacket read(FriendlyByteBuf buf) {
        return new ConfigRevisionPacket(buf.readVarInt());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(revision);
    }

    @Override
    public @NotNull Type<ConfigRevisionPacket> type() {
        return TYPE;
    }
}
