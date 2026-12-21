package mt.server;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WellRestedStateTest {

    private static WellRestedState running(int level, int ticks, boolean mvp) {
        WellRestedState state = new WellRestedState();
        state.start(level, ticks, mvp);
        return state;
    }

    private static void write(WellRestedState state, CompoundTag player) {
        TagValueOutput output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        state.write(output);
        player.merge(output.buildResult());
    }

    private static WellRestedState readSaved(CompoundTag player) {
        return WellRestedState.read(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.EMPTY, player));
    }

    private static CompoundTag legacy() {
        CompoundTag data = new CompoundTag();
        data.putInt(WellRestedState.LEVEL, 2);
        data.putInt(WellRestedState.TICKS, 500);
        data.putInt(WellRestedState.PHASE, 1);
        data.putInt(WellRestedState.MVP, 1);
        data.putString(WellRestedState.ATTRIBUTES, "minecraft:generic.max_health;minecraft:generic.movement_speed");
        data.putString(WellRestedState.EFFECTS, "minecraft:regeneration");
        data.putString("othermod_note", "kept");
        return data;
    }

    @Test
    void anIdlePlayerSavesNothing() {
        CompoundTag player = new CompoundTag();
        write(new WellRestedState(), player);

        assertTrue(player.isEmpty());
    }

    @Test
    void aRunningEffectComesBackAfterSavingAndLoading() {
        WellRestedState state = running(3, 1200, true);
        state.setPhase(1);
        state.setAttributes(Set.of("minecraft:generic.max_health"));
        state.setEffects(Set.of("minecraft:regeneration"));
        CompoundTag player = new CompoundTag();
        write(state, player);

        WellRestedState loaded = WellRestedState.read(player);

        assertTrue(loaded.running());
        assertEquals(3, loaded.level());
        assertEquals(1200, loaded.ticksRemaining());
        assertEquals(1, loaded.phase());
        assertTrue(loaded.mvp());
        assertEquals(Set.of("minecraft:generic.max_health"), loaded.attributes());
        assertEquals(Set.of("minecraft:regeneration"), loaded.effects());
    }

    @Test
    void theSavedFormatMatchesTheOneBefore17() {
        CompoundTag data = running(2, 600, false).save();

        assertEquals(Set.of(WellRestedState.LEVEL, WellRestedState.TICKS), data.keySet());
        assertEquals(2, data.getIntOr(WellRestedState.LEVEL, 0));
        assertEquals(600, data.getIntOr(WellRestedState.TICKS, 0));
    }

    @Test
    void theFirstPhaseIsSavedToo() {
        WellRestedState state = running(1, 300, false);
        state.setPhase(0);
        CompoundTag player = new CompoundTag();
        write(state, player);

        assertEquals(0, WellRestedState.read(player).phase());
    }

    @Test
    void startingAnEffectResetsThePhaseSoTheBonusesAreApplied() {
        WellRestedState state = running(2, 600, false);
        state.setPhase(2);

        state.start(4, 900, false);

        assertEquals(-1, state.phase());
    }

    @Test
    void aStoppedEffectReportsNothing() {
        WellRestedState state = running(3, 900, true);
        state.setPhase(2);

        state.stop();

        assertFalse(state.running());
        assertEquals(0, state.level());
        assertEquals(0, state.ticksRemaining());
        assertEquals(-1, state.phase());
        assertFalse(state.mvp());
    }

    @Test
    void theTimeLeftCanBeChanged() {
        WellRestedState state = running(3, 900, false);

        state.setTicksRemaining(77);

        assertEquals(77, state.ticksRemaining());
        assertEquals(77, state.save().getIntOr(WellRestedState.TICKS, 0));
    }

    @Test
    void theIdsOfBonusesStaySavedAfterTheEffectStops() {
        WellRestedState state = running(2, 600, true);
        state.setPhase(2);
        state.setAttributes(Set.of("minecraft:generic.armor"));
        state.stop();
        CompoundTag player = new CompoundTag();
        write(state, player);

        WellRestedState loaded = WellRestedState.read(player);

        assertFalse(loaded.running());
        assertEquals(0, loaded.level());
        assertEquals(0, loaded.ticksRemaining());
        assertEquals(-1, loaded.phase());
        assertFalse(loaded.mvp());
        assertEquals(Set.of("minecraft:generic.armor"), loaded.attributes());
    }

    @Test
    void anEffectSavedByOldForgeIsReadAndOnlyItsKeysAreRemoved() {
        CompoundTag player = new CompoundTag();
        player.put(WellRestedState.LEGACY_KEY, legacy());

        WellRestedState state = WellRestedState.read(player);

        assertTrue(state.running());
        assertEquals(2, state.level());
        assertEquals(500, state.ticksRemaining());
        assertEquals(1, state.phase());
        assertTrue(state.mvp());
        assertEquals(List.of("minecraft:generic.max_health", "minecraft:generic.movement_speed"), List.copyOf(state.attributes()));
        assertEquals(Set.of("minecraft:regeneration"), state.effects());
        assertEquals(Set.of("othermod_note"), player.getCompoundOrEmpty(WellRestedState.LEGACY_KEY).keySet());
    }

    @Test
    void theNewPlaceWinsOverOldKeysAndTheOldKeysAreStillRemoved() {
        CompoundTag player = new CompoundTag();
        player.put(WellRestedState.LEGACY_KEY, legacy());
        write(running(4, 100, false), player);

        WellRestedState state = WellRestedState.read(player);

        assertEquals(4, state.level());
        assertEquals(100, state.ticksRemaining());
        assertFalse(state.mvp());
        assertEquals(Set.of("othermod_note"), player.getCompoundOrEmpty(WellRestedState.LEGACY_KEY).keySet());
    }

    @Test
    void aPlayerWithoutAnyDataStartsIdleAndNothingIsAdded() {
        CompoundTag player = new CompoundTag();

        WellRestedState state = WellRestedState.read(player);

        assertFalse(state.running());
        assertEquals(0, state.level());
        assertEquals(0, state.ticksRemaining());
        assertEquals(-1, state.phase());
        assertFalse(state.mvp());
        assertTrue(state.attributes().isEmpty());
        assertTrue(state.effects().isEmpty());
        assertTrue(player.isEmpty());
    }

    @Test
    void loadingARunningEffectAsksToPutItsBonusesBackWithTheSavedHealth() {
        CompoundTag player = new CompoundTag();
        write(running(3, 1200, false), player);
        player.putFloat(WellRestedState.HEALTH, 23.0F);

        WellRestedState loaded = WellRestedState.read(player);

        assertTrue(loaded.takeReattach());
        assertFalse(loaded.takeReattach());
        assertEquals(23.0F, loaded.takeHealthToRestore());
        assertEquals(0.0F, loaded.takeHealthToRestore());
    }

    @Test
    void anEffectSavedByOldForgeAlsoPutsItsBonusesBack() {
        CompoundTag player = new CompoundTag();
        player.put(WellRestedState.LEGACY_KEY, legacy());
        player.putFloat(WellRestedState.HEALTH, 18.5F);

        WellRestedState loaded = WellRestedState.read(player);

        assertTrue(loaded.takeReattach());
        assertEquals(18.5F, loaded.takeHealthToRestore());
    }

    @Test
    void loadingWithoutAnEffectPutsNothingBack() {
        CompoundTag player = new CompoundTag();
        player.putFloat(WellRestedState.HEALTH, 20.0F);

        WellRestedState loaded = WellRestedState.read(player);

        assertFalse(loaded.takeReattach());
        assertEquals(0.0F, loaded.takeHealthToRestore());
    }

    @Test
    void anEffectThatEndsAfterLoadingPutsNothingBack() {
        CompoundTag player = new CompoundTag();
        write(running(3, 1200, false), player);
        player.putFloat(WellRestedState.HEALTH, 23.0F);
        WellRestedState loaded = WellRestedState.read(player);

        loaded.stop();

        assertFalse(loaded.takeReattach());
        assertEquals(0.0F, loaded.takeHealthToRestore());
    }

    @Test
    void startingAnEffectNeverAsksToPutBonusesBack() {
        WellRestedState state = running(3, 1200, false);

        assertFalse(state.takeReattach());
        assertFalse(state.respawned(26.0F).takeReattach());
    }

    @Test
    void leavingTheEndCarriesTheEffectAndAsksToReapplyItsBonuses() {
        WellRestedState state = running(3, 900, true);
        state.setPhase(2);
        state.setAttributes(Set.of("minecraft:generic.max_health"));
        state.setEffects(Set.of("minecraft:regeneration"));

        WellRestedState copy = state.respawned(26.0F);

        assertTrue(copy.running());
        assertEquals(3, copy.level());
        assertEquals(900, copy.ticksRemaining());
        assertTrue(copy.mvp());
        assertEquals(-1, copy.phase());
        assertTrue(copy.attributes().isEmpty());
        assertTrue(copy.effects().isEmpty());
        assertEquals(26.0F, copy.takeHealthToRestore());
        assertEquals(0.0F, copy.takeHealthToRestore());
    }

    @Test
    void leavingTheEndWithoutAnEffectCarriesNothing() {
        WellRestedState state = new WellRestedState();
        state.setAttributes(Set.of("minecraft:generic.max_health"));

        WellRestedState copy = state.respawned(20.0F);

        assertFalse(copy.running());
        assertTrue(copy.attributes().isEmpty());
        assertEquals(0.0F, copy.takeHealthToRestore());
    }

    @Test
    void anEffectThatEndsForgetsTheHealthToRestore() {
        WellRestedState copy = running(3, 900, false).respawned(26.0F);

        copy.stop();

        assertEquals(0.0F, copy.takeHealthToRestore());
    }

    @Test
    void emptyPartsOfSavedIdsAreSkippedAndTheOrderIsKept() {
        CompoundTag data = new CompoundTag();
        data.putString(WellRestedState.ATTRIBUTES, ";b;;a;");

        WellRestedState state = WellRestedState.load(data);

        assertEquals(List.of("b", "a"), List.copyOf(state.attributes()));
    }

    @Test
    void savedIdsDoNotFollowLaterChangesOfTheGivenSet() {
        WellRestedState state = new WellRestedState();
        Set<String> ids = new LinkedHashSet<>(List.of("a"));
        state.setAttributes(ids);
        state.setEffects(ids);

        ids.add("b");

        assertEquals(Set.of("a"), state.attributes());
        assertEquals(Set.of("a"), state.effects());
    }

    @Test
    void theSavedPlayerDataIsReadWithItsHealth() {
        CompoundTag player = new CompoundTag();
        write(running(4, 900, false), player);
        player.putFloat(WellRestedState.HEALTH, 17.5F);

        WellRestedState loaded = readSaved(player);

        assertTrue(loaded.running());
        assertEquals(4, loaded.level());
        assertEquals(900, loaded.ticksRemaining());
        assertEquals(17.5F, loaded.takeHealthToRestore());
    }

    @Test
    void theOldNeoForgeDataIsReadWhenTheNewPlaceIsEmpty() {
        CompoundTag player = new CompoundTag();
        player.put(WellRestedState.LEGACY_KEY, legacy());

        WellRestedState loaded = readSaved(player);

        assertTrue(loaded.running());
        assertEquals(2, loaded.level());
        assertEquals(500, loaded.ticksRemaining());
        assertTrue(loaded.mvp());
    }

    @Test
    void theNewPlaceWinsOverTheOldNeoForgeData() {
        CompoundTag player = new CompoundTag();
        write(running(5, 300, false), player);
        player.put(WellRestedState.LEGACY_KEY, legacy());

        WellRestedState loaded = readSaved(player);

        assertEquals(5, loaded.level());
        assertEquals(300, loaded.ticksRemaining());
    }

    @Test
    void anEmptyPlayerReadsAsIdle() {
        WellRestedState loaded = readSaved(new CompoundTag());

        assertFalse(loaded.running());
        assertEquals(0.0F, loaded.takeHealthToRestore());
    }

    @Test
    void aRunningEffectWithoutSavedHealthRestoresNothing() {
        CompoundTag player = new CompoundTag();
        write(running(2, 400, false), player);

        assertEquals(0.0F, readSaved(player).takeHealthToRestore());
        assertEquals(0.0F, WellRestedState.read(player).takeHealthToRestore());
    }
}
