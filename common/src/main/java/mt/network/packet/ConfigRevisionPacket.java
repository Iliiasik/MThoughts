package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record ConfigRevisionPacket(int revision) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("config_revision");

    public static ConfigRevisionPacket read(FriendlyByteBuf buf) {
        return new ConfigRevisionPacket(buf.readVarInt());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(revision);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
