package mt.network.packet;

import mt.common.LocalizedText;
import mt.network.MTPacket;
import mt.server.AchievementDefinition;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record SyncAchievementsPacket(List<AchievementDefinition> achievements) implements MTPacket {
    public static final Type<SyncAchievementsPacket> TYPE = MTPacket.type("sync_achievements");
    public static final StreamCodec<FriendlyByteBuf, SyncAchievementsPacket> CODEC = MTPacket.codec(SyncAchievementsPacket::read);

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
        int size = buf.readVarInt();
        Map<String, String> values = new HashMap<>();
        for (int i = 0; i < size; i++) values.put(buf.readUtf(), buf.readUtf());
        return LocalizedText.of(values);
    }

    private static void writeText(FriendlyByteBuf buf, LocalizedText text) {
        Map<String, String> values = text == null ? Map.of() : text.values();
        buf.writeVarInt(values.size());
        values.forEach((key, value) -> {
            buf.writeUtf(key);
            buf.writeUtf(value);
        });
    }

    @Override
    public @NotNull Type<SyncAchievementsPacket> type() {
        return TYPE;
    }
}
