package mt.network.packet;

import mt.MTConstants;
import mt.common.UserSlide;
import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record UserContentPacket(Map<String, List<UserSlide>> content) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("user_content");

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
    public ResourceLocation id() {
        return ID;
    }
}
