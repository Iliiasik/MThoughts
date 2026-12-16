package mt.server;

import mt.MTConstants;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class WellRestedBuffs {
    private static final Logger LOGGER = MTConstants.LOGGER;

    private static final Set<String> REPORTED_MISSING = new HashSet<>();

    private WellRestedBuffs() {}

    public static void apply(ServerPlayer player, MidnightThoughtsConfig.WellRestedLevel level,
            int phaseIndex, int ticksRemaining, int totalTicks) {
        applyAttributes(player, level.attributes, phaseIndex);
        applyEffects(player, level.effects, phaseIndex, ticksRemaining, totalTicks);
    }

    static void reattach(ServerPlayer player, MidnightThoughtsConfig.WellRestedLevel level, int phaseIndex) {
        applyAttributes(player, level.attributes, phaseIndex);
    }

    public static void removeAll(ServerPlayer player) {
        WellRestedState state = WellRestedState.of(player);
        state.attributes().forEach(id -> removeAttribute(player, id));
        state.effects().forEach(id -> removeEffect(player, id));
        state.setAttributes(Set.of());
        state.setEffects(Set.of());
    }

    public static void clearCache() {
        REPORTED_MISSING.clear();
    }

    private static void applyAttributes(ServerPlayer player,
            List<MidnightThoughtsConfig.AttributeBonus> bonuses, int phaseIndex) {
        Set<String> previous = WellRestedState.of(player).attributes();
        Set<String> current = new LinkedHashSet<>();

        for (MidnightThoughtsConfig.AttributeBonus bonus : bonuses) {
            Holder.Reference<Attribute> attribute = resolve(BuiltInRegistries.ATTRIBUTE, bonus.id);
            if (attribute == null) continue;
            String canonical = attribute.key().location().toString();
            if (current.contains(canonical)) continue;
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) continue;
            ResourceLocation id = modifierId(canonical);
            instance.removeModifier(id);
            instance.addTransientModifier(new AttributeModifier(id, phaseValue(bonus, phaseIndex), operationOf(bonus.operation)));
            current.add(canonical);
        }

        for (String id : previous) {
            if (!current.contains(id)) removeAttribute(player, id);
        }

        WellRestedState.of(player).setAttributes(current);
    }

    private static void applyEffects(ServerPlayer player,
            List<MidnightThoughtsConfig.EffectBonus> bonuses,
            int phaseIndex, int ticksRemaining, int totalTicks) {
        Set<String> previous = WellRestedState.of(player).effects();
        Set<String> seen = new LinkedHashSet<>();
        Set<String> current = new LinkedHashSet<>();

        for (MidnightThoughtsConfig.EffectBonus bonus : bonuses) {
            Holder.Reference<MobEffect> effect = resolve(BuiltInRegistries.MOB_EFFECT, bonus.id);
            if (effect == null) continue;
            String canonical = effect.key().location().toString();
            if (!seen.add(canonical)) continue;

            int amplifier = phaseAmplifier(bonus, phaseIndex);
            if (amplifier < 0) continue;
            if (previous.contains(canonical)) player.removeEffect(effect);
            int duration = effectTicks(bonus, phaseIndex, ticksRemaining, totalTicks);
            player.addEffect(new MobEffectInstance(effect, duration, amplifier, true, false, true));
            current.add(canonical);
        }

        for (String id : previous) {
            if (!current.contains(id)) removeEffect(player, id);
        }

        WellRestedState.of(player).setEffects(current);
    }

    private static double phaseValue(MidnightThoughtsConfig.AttributeBonus bonus, int phaseIndex) {
        return switch (phaseIndex) {
            case 0 -> bonus.phase1;
            case 1 -> bonus.phase2;
            default -> bonus.phase3;
        };
    }

    static int effectTicks(MidnightThoughtsConfig.EffectBonus bonus, int phaseIndex, int ticksRemaining, int totalTicks) {
        int phaseTicks = totalTicks / WellRestedEffect.PHASES;
        int last = phaseIndex;
        int amplifier = phaseAmplifier(bonus, phaseIndex);
        while (last < WellRestedEffect.PHASES - 1 && phaseAmplifier(bonus, last + 1) == amplifier) last++;
        if (phaseTicks <= 0 || last == WellRestedEffect.PHASES - 1) return Math.max(1, ticksRemaining);
        return Math.max(1, (last + 1) * phaseTicks - (totalTicks - ticksRemaining));
    }

    private static int phaseAmplifier(MidnightThoughtsConfig.EffectBonus bonus, int phaseIndex) {
        return switch (phaseIndex) {
            case 0 -> bonus.phase1;
            case 1 -> bonus.phase2;
            default -> bonus.phase3;
        };
    }

    private static void removeAttribute(ServerPlayer player, String id) {
        Holder.Reference<Attribute> attribute = resolve(BuiltInRegistries.ATTRIBUTE, id);
        if (attribute == null) return;
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) instance.removeModifier(modifierId(id));
    }

    private static void removeEffect(ServerPlayer player, String id) {
        Holder.Reference<MobEffect> effect = resolve(BuiltInRegistries.MOB_EFFECT, id);
        if (effect != null) player.removeEffect(effect);
    }

    private static AttributeModifier.Operation operationOf(String operation) {
        return switch (operation) {
            case MidnightThoughtsConfig.OPERATION_MULTIPLIED_BASE -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case MidnightThoughtsConfig.OPERATION_MULTIPLIED_TOTAL -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> AttributeModifier.Operation.ADD_VALUE;
        };
    }

    private static <T> Holder.Reference<T> resolve(Registry<T> registry, String rawId) {
        ResourceLocation location = ResourceLocation.tryParse(rawId);
        Optional<Holder.Reference<T>> holder = location == null
                ? Optional.empty()
                : registry.getHolder(ResourceKey.create(registry.key(), location));
        if (holder.isEmpty()) {
            warnMissing(rawId);
            return null;
        }
        return holder.get();
    }

    private static void warnMissing(String rawId) {
        if (REPORTED_MISSING.add(rawId)) {
            LOGGER.warn("Well Rested bonus references unknown id '{}', it will be skipped", rawId);
        }
    }

    private static ResourceLocation modifierId(String rawId) {
        StringBuilder path = new StringBuilder("well_rested/");
        for (int i = 0; i < rawId.length(); i++) {
            char c = Character.toLowerCase(rawId.charAt(i));
            boolean allowed = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '-' || c == '/';
            path.append(allowed ? c : '_');
        }
        return MTConstants.id(path.toString());
    }
}
