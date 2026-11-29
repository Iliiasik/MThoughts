package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record RequestComfortPacket(BlockPos pos) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("request_comfort");

    public static RequestComfortPacket read(FriendlyByteBuf buf) {
        return new RequestComfortPacket(buf.readBlockPos());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
