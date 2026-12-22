package mt.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.List;

public final class WellRestedMigration {
    static final String OLD_KEY = "NeoForgeData";
    private static final List<String> FIELDS = List.of(WellRestedState.LEVEL, WellRestedState.TICKS, WellRestedState.PHASE,
            WellRestedState.MVP, WellRestedState.ATTRIBUTES, WellRestedState.EFFECTS);

    private WellRestedMigration() {}

    public static CompoundTag upgrade(CompoundTag playerTag) {
        CompoundTag old = playerTag.getCompound(OLD_KEY);
        CompoundTag moved = new CompoundTag();
        for (String field : FIELDS) {
            Tag value = old.get(field);
            if (value == null) continue;
            moved.put(field, value);
            old.remove(field);
        }
        if (!moved.isEmpty() && !playerTag.contains(WellRestedState.KEY, Tag.TAG_COMPOUND)) {
            playerTag.put(WellRestedState.KEY, moved);
        }
        return playerTag;
    }
}
