package mt.network.packet;

import mt.MTConstants;
import mt.network.MTPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record ComfortInfoPacket(BlockPos pos, int total, int found, List<Integer> weights, boolean nightmare,
                                boolean sleepBlocked) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("comfort_info");
    public static final String[] CATEGORIES = {
            "lighting", "carpet", "furniture", "decoration", "structure", "macabre", "hostile", "dark"
    };

    public static ComfortInfoPacket read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int total = buf.readVarInt();
        int found = buf.readVarInt();
        int count = buf.readVarInt();
        List<Integer> weights = new ArrayList<>(count);
        for (int i = 0; i < count; i++) weights.add(buf.readVarInt());
        return new ComfortInfoPacket(pos, total, found, List.copyOf(weights), buf.readBoolean(), buf.readBoolean());
    }

    public boolean has(int category) {
        return (found & (1 << category)) != 0;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(total);
        buf.writeVarInt(found);
        buf.writeVarInt(weights.size());
        for (int weight : weights) buf.writeVarInt(weight);
        buf.writeBoolean(nightmare);
        buf.writeBoolean(sleepBlocked);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
