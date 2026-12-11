package mt.network.packet;

import mt.MTConstants;
import mt.common.LocalizedText;
import mt.network.MTPacket;
import mt.server.AchievementDefinition;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public record SyncAchievementsPacket(List<AchievementDefinition> achievements) implements MTPacket {
    public static final ResourceLocation ID = MTConstants.id("sync_achievements");

    public static SyncAchievementsPacket read(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<AchievementDefinition> list = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            AchievementDefinition def = new AchievementDefinition();
            def.id = buf.readUtf();
            def.name = readText(buf);
            LocalizedText tooltip = readText(buf);
            def.tooltip = tooltip.isBlank() ? null : tooltip;
            list.add(def);
        }
        return new SyncAchievementsPacket(list);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(achievements().size());
        for (AchievementDefinition def : achievements()) {
            buf.writeUtf(def.id);
            writeText(buf, def.name);
            writeText(buf, def.tooltip);
        }
    }

    private static LocalizedText readText(FriendlyByteBuf buf) {
        return LocalizedText.of(buf.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readUtf));
    }

    private static void writeText(FriendlyByteBuf buf, LocalizedText text) {
        buf.writeMap(text == null ? Map.of() : text.values(), FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeUtf);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
}
