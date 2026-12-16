package mt.network.packet;

import mt.common.UserSlide;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record UserContentPacket(Map<String, List<UserSlide>> content) implements MTPacket {
    public static final Type<UserContentPacket> TYPE = MTPacket.type("user_content");
    public static final StreamCodec<FriendlyByteBuf, UserContentPacket> CODEC = MTPacket.codec(UserContentPacket::read);

    public static UserContentPacket read(FriendlyByteBuf buf) {
        int mapSize = buf.readVarInt();
        Map<String, List<UserSlide>> map = new HashMap<>();
        for (int i = 0; i < mapSize; i++) {
            String key = buf.readUtf();
            int listSize = buf.readVarInt();
            List<UserSlide> list = new ArrayList<>();
            for (int j = 0; j < listSize; j++) {
                String text = buf.readUtf();
                list.add(new UserSlide(text, UserSlide.clampRarity(buf.readFloat())));
            }
            map.put(key, list);
        }
        return new UserContentPacket(map);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(content().size());
        for (Map.Entry<String, List<UserSlide>> entry : content().entrySet()) {
            buf.writeUtf(entry.getKey());
            buf.writeVarInt(entry.getValue().size());
            for (UserSlide slide : entry.getValue()) {
                buf.writeUtf(slide.text());
                buf.writeFloat(slide.rarity());
            }
        }
    }

    @Override
    public @NotNull Type<UserContentPacket> type() {
        return TYPE;
    }
}
