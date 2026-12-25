package mt.server;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WellRestedMigrationTest {

    private static CompoundTag savedBy165() {
        CompoundTag data = new CompoundTag();
        data.putInt(WellRestedState.LEVEL, 2);
        data.putInt(WellRestedState.TICKS, 500);
        data.putInt(WellRestedState.PHASE, 1);
        data.putInt(WellRestedState.MVP, 1);
        data.putString(WellRestedState.ATTRIBUTES, "minecraft:generic.max_health;minecraft:generic.movement_speed");
        data.putString(WellRestedState.EFFECTS, "minecraft:regeneration");
        data.putString("othermod_note", "kept");
        CompoundTag player = new CompoundTag();
        player.put(WellRestedMigration.OLD_KEY, data);
        return player;
    }

    private static Set<String> oldKeys(CompoundTag player) {
        return player.getCompound(WellRestedMigration.OLD_KEY).getAllKeys();
    }

    @Test
    void anEffectSavedBy165IsReadAndOnlyItsKeysAreRemoved() {
        CompoundTag player = savedBy165();

        WellRestedState state = WellRestedState.read(WellRestedMigration.upgrade(player));

        assertTrue(state.running());
        assertEquals(2, state.level());
        assertEquals(500, state.ticksRemaining());
        assertEquals(1, state.phase());
        assertTrue(state.mvp());
        assertEquals(List.of("minecraft:generic.max_health", "minecraft:generic.movement_speed"), List.copyOf(state.attributes()));
        assertEquals(Set.of("minecraft:regeneration"), state.effects());
        assertEquals(Set.of("othermod_note"), oldKeys(player));
    }

    @Test
    void theNewPlaceWinsOverOldKeysAndTheOldKeysAreStillRemoved() {
        CompoundTag player = savedBy165();
        WellRestedState current = new WellRestedState();
        current.start(4, 100, false);
        current.write(player);

        WellRestedState state = WellRestedState.read(WellRestedMigration.upgrade(player));

        assertEquals(4, state.level());
        assertEquals(100, state.ticksRemaining());
        assertFalse(state.mvp());
        assertEquals(Set.of("othermod_note"), oldKeys(player));
    }

    @Test
    void anEffectSavedBy165AlsoPutsItsBonusesBack() {
        CompoundTag player = savedBy165();
        player.putFloat(WellRestedState.HEALTH, 18.5F);

        WellRestedState state = WellRestedState.read(WellRestedMigration.upgrade(player));

        assertTrue(state.takeReattach());
        assertEquals(18.5F, state.takeHealthToRestore());
    }

    @Test
    void aPlainEffectWithoutTheMvpMarkKeepsItsBonuses() {
        CompoundTag player = savedBy165();
        player.getCompound(WellRestedMigration.OLD_KEY).remove(WellRestedState.MVP);

        WellRestedState state = WellRestedState.read(WellRestedMigration.upgrade(player));

        assertTrue(state.running());
        assertFalse(state.mvp());
        assertEquals(2, state.attributes().size());
        assertEquals(Set.of("minecraft:regeneration"), state.effects());
        assertEquals(Set.of("othermod_note"), oldKeys(player));
    }

    @Test
    void aPlayerWithoutOldDataIsLeftUntouched() {
        CompoundTag empty = new CompoundTag();
        assertSame(empty, WellRestedMigration.upgrade(empty));
        assertTrue(empty.isEmpty());

        CompoundTag otherMod = new CompoundTag();
        otherMod.putString("othermod_note", "kept");
        CompoundTag player = new CompoundTag();
        player.put(WellRestedMigration.OLD_KEY, otherMod);
        CompoundTag before = player.copy();
        assertEquals(before, WellRestedMigration.upgrade(player));
    }

    @Test
    void upgradingTwiceChangesNothingMore() {
        CompoundTag once = WellRestedMigration.upgrade(savedBy165()).copy();

        assertEquals(once, WellRestedMigration.upgrade(once.copy()));
    }
}
