package mt.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class WellRestedState {
    static final String KEY = "midnightthoughts";
    static final String LEGACY_KEY = "NeoForgeData";
    static final String LEVEL = "mt_well_rested_level";
    static final String TICKS = "mt_well_rested_ticks_remaining";
    static final String PHASE = "mt_well_rested_phase";
    static final String MVP = "mt_well_rested_mvp_flag";
    static final String ATTRIBUTES = "mt_well_rested_attributes";
    static final String EFFECTS = "mt_well_rested_effects";
    static final String HEALTH = "Health";
    private static final List<String> KEYS = List.of(LEVEL, TICKS, PHASE, MVP, ATTRIBUTES, EFFECTS);
    private static final String SEPARATOR = ";";

    private boolean running;
    private int level;
    private int ticksRemaining;
    private int phase = -1;
    private boolean mvp;
    private Set<String> attributes = Set.of();
    private Set<String> effects = Set.of();
    private float healthToRestore;
    private boolean reattach;

    public static WellRestedState of(ServerPlayer player) {
        return ((WellRestedHolder) player).midnightthoughts$wellRested();
    }

    public static WellRestedState read(ValueInput input) {
        CompoundTag playerTag = new CompoundTag();
        input.read(KEY, CompoundTag.CODEC).ifPresent(data -> playerTag.put(KEY, data));
        input.read(LEGACY_KEY, CompoundTag.CODEC).ifPresent(data -> playerTag.put(LEGACY_KEY, data));
        playerTag.putFloat(HEALTH, input.getFloatOr(HEALTH, 0.0f));
        return read(playerTag);
    }

    static WellRestedState read(CompoundTag playerTag) {
        CompoundTag legacy = playerTag.getCompoundOrEmpty(LEGACY_KEY);
        WellRestedState state = load(playerTag.getCompound(KEY).orElse(legacy));
        clearLegacy(legacy);
        if (state.running) {
            state.reattach = true;
            state.healthToRestore = playerTag.getFloatOr(HEALTH, 0.0f);
        }
        return state;
    }

    public static void clearLegacy(CompoundTag legacy) {
        KEYS.forEach(legacy::remove);
    }

    public void write(ValueOutput output) {
        CompoundTag data = save();
        if (!data.isEmpty()) output.store(KEY, CompoundTag.CODEC, data);
    }

    public WellRestedState respawned(float health) {
        WellRestedState copy = new WellRestedState();
        if (!running) return copy;
        copy.running = true;
        copy.level = level;
        copy.ticksRemaining = ticksRemaining;
        copy.mvp = mvp;
        copy.healthToRestore = health;
        return copy;
    }

    static WellRestedState load(CompoundTag data) {
        WellRestedState state = new WellRestedState();
        state.running = data.contains(TICKS);
        state.level = data.getIntOr(LEVEL, 0);
        state.ticksRemaining = data.getIntOr(TICKS, 0);
        state.phase = data.getIntOr(PHASE, -1);
        state.mvp = data.getIntOr(MVP, 0) == 1;
        state.attributes = ids(data.getStringOr(ATTRIBUTES, ""));
        state.effects = ids(data.getStringOr(EFFECTS, ""));
        return state;
    }

    CompoundTag save() {
        CompoundTag data = new CompoundTag();
        if (running) {
            data.putInt(LEVEL, level);
            data.putInt(TICKS, ticksRemaining);
            if (phase >= 0) data.putInt(PHASE, phase);
            if (mvp) data.putInt(MVP, 1);
        }
        if (!attributes.isEmpty()) data.putString(ATTRIBUTES, String.join(SEPARATOR, attributes));
        if (!effects.isEmpty()) data.putString(EFFECTS, String.join(SEPARATOR, effects));
        return data;
    }

    void start(int level, int ticks, boolean mvp) {
        running = true;
        this.level = level;
        ticksRemaining = ticks;
        phase = -1;
        this.mvp = mvp;
    }

    void stop() {
        running = false;
        level = 0;
        ticksRemaining = 0;
        phase = -1;
        mvp = false;
        healthToRestore = 0;
        reattach = false;
    }

    boolean running() {
        return running;
    }

    int level() {
        return level;
    }

    int ticksRemaining() {
        return ticksRemaining;
    }

    public void setTicksRemaining(int ticks) {
        ticksRemaining = ticks;
    }

    int phase() {
        return phase;
    }

    void setPhase(int phase) {
        this.phase = phase;
    }

    boolean mvp() {
        return mvp;
    }

    Set<String> attributes() {
        return attributes;
    }

    void setAttributes(Set<String> ids) {
        attributes = frozen(ids);
    }

    Set<String> effects() {
        return effects;
    }

    void setEffects(Set<String> ids) {
        effects = frozen(ids);
    }

    float takeHealthToRestore() {
        float health = healthToRestore;
        healthToRestore = 0;
        return health;
    }

    boolean takeReattach() {
        boolean wanted = reattach;
        reattach = false;
        return wanted;
    }

    private static Set<String> ids(String joined) {
        Set<String> ids = new LinkedHashSet<>();
        for (String id : joined.split(SEPARATOR)) {
            if (!id.isEmpty()) ids.add(id);
        }
        return frozen(ids);
    }

    private static Set<String> frozen(Set<String> ids) {
        return ids.isEmpty() ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(ids));
    }
}
