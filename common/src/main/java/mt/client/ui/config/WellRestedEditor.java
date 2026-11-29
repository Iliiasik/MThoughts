package mt.client.ui.config;

import mt.config.MidnightThoughtsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;

final class WellRestedEditor {
    private static final String KEY = "screen.midnightthoughts.config.editor.";
    private static final String TOAST_COPIED = "screen.midnightthoughts.config.toast.copied";
    private static final List<String> OPERATIONS = List.of(MidnightThoughtsConfig.OPERATION_ADD_VALUE,
            MidnightThoughtsConfig.OPERATION_MULTIPLIED_BASE, "add_multiplied_total");
    private static final List<Integer> LEVELS = List.of(1, 2, 3, 4, 5);
    private static final Set<String> HIDDEN = Set.of("forge:nametag_distance");
    private static final int LEVEL_WIDTH = 24;
    private static final int PHASE_WIDTH = 48;
    private static final int TYPE_WIDTH = 110;
    private static final int ID_WIDTH = 150;
    private static final int ADD_WIDTH = 140;
    private static final int FIELD_WIDTH = 48;
    private static final int SWITCH_WIDTH = 220;
    private static final int SWITCH_PADDING = 8;
    private static final int LEVELS_HEIGHT = 40;
    private static final int MAX_DURATION = 1440;
    private static final float MAX_BONUS = 10000f;
    private static final int MAX_LEVEL = 256;
    private static final float PERCENT = 100f;
    private static final Map<ResourceKey<?>, List<String>> IDS = new HashMap<>();

    private int level = 1;
    private boolean effects;

    static boolean valid(MidnightThoughtsConfig config) {
        List<String> attributes = ids(Registries.ATTRIBUTE);
        List<String> effects = ids(Registries.MOB_EFFECT);
        for (MidnightThoughtsConfig.WellRestedLevel level : config.getWellRested().levels.values()) {
            for (MidnightThoughtsConfig.AttributeBonus bonus : level.attributes) {
                if (!attributes.contains(IdField.normalize(bonus.id))) return false;
            }
            for (MidnightThoughtsConfig.EffectBonus bonus : level.effects) {
                if (!effects.contains(IdField.normalize(bonus.id))) return false;
            }
        }
        return true;
    }

    private static List<String> ids(ResourceKey<?> registry) {
        return IDS.computeIfAbsent(registry, WellRestedEditor::collect);
    }

    private static List<String> collect(ResourceKey<?> registry) {
        List<String> ids = new ArrayList<>();
        var entries = BuiltInRegistries.REGISTRY.get(registry.location());
        if (entries == null) return List.of();
        AttributeSupplier player = DefaultAttributes.getSupplier(EntityType.PLAYER);
        for (ResourceLocation id : entries.keySet()) {
            if (entries.get(id) instanceof Attribute attribute && !player.hasAttribute(attribute)) continue;
            if (HIDDEN.contains(id.toString())) continue;
            ids.add(id.toString());
        }
        ids.sort(null);
        return List.copyOf(ids);
    }

    private static Component displayName(ResourceKey<?> registry, String id) {
        ResourceLocation location = ResourceLocation.tryParse(IdField.normalize(id));
        var entries = BuiltInRegistries.REGISTRY.get(registry.location());
        Object value = location == null || entries == null || !entries.containsKey(location) ? null : entries.get(location);
        if (value instanceof Attribute attribute) return Component.translatable(attribute.getDescriptionId());
        if (value instanceof MobEffect effect) return effect.getDisplayName();
        return Component.translatable(KEY + "well_rested.unknown");
    }

    private static Component text(String key) {
        return Component.translatable(KEY + key);
    }

    private static boolean percent(String operation) {
        return !MidnightThoughtsConfig.OPERATION_ADD_VALUE.equals(operation);
    }

    void build(ConfigView view, ConfigView.Area area, ConfigView.Host host) {
        boolean editable = host.canEdit();
        MidnightThoughtsConfig.WellRestedSettings settings = host.draft().config.getWellRested();
        MidnightThoughtsConfig.WellRestedLevel current = settings.getLevel(level);
        Reveal shown = new Reveal(() -> settings.enabled);

        PageKit.Label enabledLabel = new PageKit.Label(text("well_rested.enabled"), text("well_rested.enabled.description"));
        ToggleButton enabled = new ToggleButton(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT,
                text("well_rested.enabled"), settings.enabled, value -> settings.enabled = value, host::changed);
        enabled.active = editable;
        enabled.setX(area.right() - enabled.getWidth());
        enabled.setY(area.top() + PageKit.controlY(enabled));
        view.widgets.add(enabled);
        view.painters.add((graphics, mouseX, mouseY, alpha) -> {
            enabledLabel.render(graphics, area.left(), area.top(), PageKit.labelWidth(area.width(), enabled), editable,
                    alpha, mouseX, mouseY);
            PageKit.divider(graphics, area.left(), area.width(), area.top() + PageKit.OPTION_HEIGHT - 3, alpha);
        });

        ScrollPage page = new ScrollPage(area.left(), area.top() + PageKit.OPTION_HEIGHT + 4,
                area.right() + ScrollPage.GUTTER, area.bottom());
        page.setVisibility(shown);
        int width = page.contentWidth();
        Font font = Minecraft.getInstance().font;
        DoubleSupplier content = host.content();

        ScrollPage.Block levels = page.block(LEVELS_HEIGHT);
        Component levelText = text("well_rested.level");
        levels.paint(0, 12, (graphics, x, y, w, alpha, mouseX, mouseY) -> ConfigStyle.text(graphics, font,
                levelText.getString(), x + (w - font.width(levelText)) / 2, y, ConfigStyle.TEXT, alpha * ConfigStyle.QUIET));
        int levelsWidth = LEVELS.size() * LEVEL_WIDTH + (LEVELS.size() - 1) * PageKit.GAP;
        for (int i = 0; i < LEVELS.size(); i++) {
            int number = LEVELS.get(i);
            StyledButton button = new StyledButton(0, 0, LEVEL_WIDTH, ConfigStyle.FIELD_HEIGHT,
                    Component.literal(String.valueOf(number)), b -> {
                        level = number;
                        host.swap();
                    });
            button.setSelected(number == level);
            levels.add(button, (width - levelsWidth) / 2 + i * (LEVEL_WIDTH + PageKit.GAP), 12);
        }

        List<AbstractWidget> sources = new ArrayList<>();
        for (int number : LEVELS) {
            StyledButton button = new StyledButton(0, 0, LEVEL_WIDTH, ConfigStyle.FIELD_HEIGHT,
                    Component.literal(String.valueOf(number)), b -> {
                        settings.levels.put("level" + level, copy(settings.getLevel(number)));
                        host.changed();
                        host.rebuild();
                        host.announce(Component.translatable(TOAST_COPIED, number));
                    });
            button.active = editable && number != level;
            sources.add(button);
        }
        PageKit.option(page.fade(content), width, text("well_rested.copy"),
                text("well_rested.copy.description"), true, sources.toArray(AbstractWidget[]::new));

        NumberField duration = NumberField.ofInt(FIELD_WIDTH, text("well_rested.duration"),
                current.durationMinutes, 1, MAX_DURATION, null, value -> current.durationMinutes = value, host);
        duration.setEditable(editable);
        PageKit.option(page.fade(content), width, text("well_rested.duration"),
                text("well_rested.duration.description"), true, duration);
        NumberField regen = NumberField.ofFloat(FIELD_WIDTH, text("well_rested.regen"),
                current.regenBonus * PERCENT, 0f, PERCENT, value -> current.regenBonus = value / PERCENT, host);
        regen.setEditable(editable);
        PageKit.option(page.fade(content), width, text("well_rested.regen"),
                text("well_rested.regen.description"), false, regen);

        SegmentSwitch tables = new SegmentSwitch(Math.min(SWITCH_WIDTH, width), ConfigStyle.FIELD_HEIGHT,
                text("well_rested.attributes"), text("well_rested.effects"), effects, value -> effects = value);
        page.block(ConfigStyle.FIELD_HEIGHT + SWITCH_PADDING * 2).add(tables, (width - tables.getWidth()) / 2, SWITCH_PADDING);

        Reveal effectsShown = new Reveal(() -> effects, Reveal.DURATION_MS * 2);
        ScrollPage.Block attributes = page.layer(tableHeight(current.attributes.size()),
                () -> content.getAsDouble() * Math.max(0.0, 1.0 - effectsShown.getAsDouble() * 2.0));
        int attributesEnd = attributeTable(attributes, current, width, editable, host);
        StyledButton addAttribute = new StyledButton(0, 0, ADD_WIDTH, ConfigStyle.FIELD_HEIGHT,
                text("well_rested.add_attribute"), b -> {
                    current.attributes.add(MidnightThoughtsConfig.attributeBonus(MidnightThoughtsConfig.ATTRIBUTE_MAX_HEALTH,
                            MidnightThoughtsConfig.OPERATION_ADD_VALUE, 0, 0, 0));
                    host.changed();
                    host.rebuild();
                });
        addAttribute.active = editable;
        attributes.add(addAttribute, (width - ADD_WIDTH) / 2, attributesEnd + 8);

        ScrollPage.Block bonuses = page.layer(tableHeight(current.effects.size()),
                () -> content.getAsDouble() * Math.max(0.0, effectsShown.getAsDouble() * 2.0 - 1.0));
        int effectsEnd = effectTable(bonuses, current, width, editable, host);
        StyledButton addEffect = new StyledButton(0, 0, ADD_WIDTH, ConfigStyle.FIELD_HEIGHT,
                text("well_rested.add_effect"), b -> {
                    MidnightThoughtsConfig.EffectBonus bonus = new MidnightThoughtsConfig.EffectBonus();
                    bonus.id = "minecraft:regeneration";
                    current.effects.add(bonus);
                    host.changed();
                    host.rebuild();
                });
        addEffect.active = editable;
        bonuses.add(addEffect, (width - ADD_WIDTH) / 2, effectsEnd + 8);
        view.lists.add(page);
    }

    private static int tableHeight(int rows) {
        return PageKit.ROW * (rows == 0 ? 1 : rows + 1) + 8 + ConfigStyle.FIELD_HEIGHT + 12;
    }

    private static int attributeTable(ScrollPage.Block page, MidnightThoughtsConfig.WellRestedLevel level, int width,
                                      boolean editable, ConfigView.Host host) {
        int y = 0;
        PageKit.Table table = PageKit.table(width, new int[]{ID_WIDTH, TYPE_WIDTH, PHASE_WIDTH, PHASE_WIDTH, PHASE_WIDTH}, true);
        int idWidth = table.widths()[0];
        if (level.attributes.isEmpty()) {
            return PageKit.empty(page, y, text("well_rested.attributes.empty"));
        }
        PageKit.tableRow(page, y, table, true, false);
        y = PageKit.columns(page, y, table, PageKit.head(idWidth, text("well_rested.attribute")),
                PageKit.head(TYPE_WIDTH, text("well_rested.type")), PageKit.head(PHASE_WIDTH, text("well_rested.start")),
                PageKit.head(PHASE_WIDTH, text("well_rested.middle")), PageKit.head(PHASE_WIDTH, text("well_rested.end")));
        List<String> ids = ids(Registries.ATTRIBUTE);
        int index = 0;
        for (MidnightThoughtsConfig.AttributeBonus bonus : level.attributes) {
            PageKit.tableRow(page, y, table, false, index++ % 2 == 1);
            IdField id = new IdField(idWidth, text("well_rested.attribute"), ids,
                    value -> displayName(Registries.ATTRIBUTE, value), bonus.id, value -> {
                        bonus.id = value;
                        host.changed();
                    });
            id.setEditable(editable);
            id.setFlat();
            CycleSelector<String> operation = new CycleSelector<>(TYPE_WIDTH, ConfigStyle.FIELD_HEIGHT,
                    text("well_rested.type"), OPERATIONS,
                    OPERATIONS.contains(bonus.operation) ? bonus.operation : OPERATIONS.get(0),
                    value -> Component.translatable(KEY + "operation." + value), value -> {
                        float before = percent(bonus.operation) ? PERCENT : 1f;
                        float after = percent(value) ? PERCENT : 1f;
                        bonus.phase1 = bonus.phase1 * before / after;
                        bonus.phase2 = bonus.phase2 * before / after;
                        bonus.phase3 = bonus.phase3 * before / after;
                        bonus.operation = value;
                    }, () -> {
                        host.changed();
                        host.rebuild();
                    });
            operation.active = editable;
            operation.setFlat();
            float scale = percent(bonus.operation) ? PERCENT : 1f;
            y = PageKit.columns(page, y, table, id, operation,
                    phase(bonus.phase1, scale, editable, value -> bonus.phase1 = value, host),
                    phase(bonus.phase2, scale, editable, value -> bonus.phase2 = value, host),
                    phase(bonus.phase3, scale, editable, value -> bonus.phase3 = value, host));
            PageKit.trailing(page, y - PageKit.ROW, table, remove(editable, () -> level.attributes.remove(bonus), host));
        }
        return y;
    }

    private static int effectTable(ScrollPage.Block page, MidnightThoughtsConfig.WellRestedLevel level, int width,
                                   boolean editable, ConfigView.Host host) {
        int y = 0;
        PageKit.Table table = PageKit.table(width, new int[]{ID_WIDTH, PHASE_WIDTH, PHASE_WIDTH, PHASE_WIDTH}, true);
        int idWidth = table.widths()[0];
        if (level.effects.isEmpty()) return PageKit.empty(page, y, text("well_rested.effects.empty"));
        PageKit.tableRow(page, y, table, true, false);
        y = PageKit.columns(page, y, table, PageKit.head(idWidth, text("well_rested.effect")),
                PageKit.head(PHASE_WIDTH, text("well_rested.start")), PageKit.head(PHASE_WIDTH, text("well_rested.middle")),
                PageKit.head(PHASE_WIDTH, text("well_rested.end")));
        List<String> ids = ids(Registries.MOB_EFFECT);
        int index = 0;
        for (MidnightThoughtsConfig.EffectBonus bonus : level.effects) {
            PageKit.tableRow(page, y, table, false, index++ % 2 == 1);
            IdField id = new IdField(idWidth, text("well_rested.effect"), ids,
                    value -> displayName(Registries.MOB_EFFECT, value), bonus.id, value -> {
                        bonus.id = value;
                        host.changed();
                    });
            id.setEditable(editable);
            id.setFlat();
            y = PageKit.columns(page, y, table, id,
                    effectLevel(bonus.phase1, editable, value -> bonus.phase1 = value, host),
                    effectLevel(bonus.phase2, editable, value -> bonus.phase2 = value, host),
                    effectLevel(bonus.phase3, editable, value -> bonus.phase3 = value, host));
            PageKit.trailing(page, y - PageKit.ROW, table, remove(editable, () -> level.effects.remove(bonus), host));
        }
        return y;
    }

    private static NumberField phase(float value, float scale, boolean editable, ConfigView.FloatSetter setter,
                                     ConfigView.Host host) {
        NumberField field = NumberField.ofFloat(PHASE_WIDTH, text("well_rested.phases"),
                value * scale, -MAX_BONUS, MAX_BONUS, shown -> setter.set(shown / scale), host);
        field.setEditable(editable);
        field.setFlat();
        return field;
    }

    private static NumberField effectLevel(int amplifier, boolean editable, IntConsumer setter, ConfigView.Host host) {
        NumberField field = NumberField.ofInt(PHASE_WIDTH, text("well_rested.effect_levels"),
                amplifier + 1, 1, MAX_LEVEL, 0, shown -> setter.accept(shown - 1), host);
        field.setEditable(editable);
        field.setFlat();
        return field;
    }

    private static DeleteButton remove(boolean editable, Runnable action, ConfigView.Host host) {
        DeleteButton button = new DeleteButton(PageKit.TRAILING_SIZE, PageKit.TRAILING_SIZE,
                text("delete"), b -> {
            action.run();
            host.changed();
            host.rebuild();
        });
        button.active = editable;
        return button;
    }

    private static MidnightThoughtsConfig.WellRestedLevel copy(MidnightThoughtsConfig.WellRestedLevel source) {
        MidnightThoughtsConfig.WellRestedLevel level = new MidnightThoughtsConfig.WellRestedLevel(
                source.durationMinutes, source.regenBonus);
        for (MidnightThoughtsConfig.AttributeBonus bonus : source.attributes) {
            level.attributes.add(MidnightThoughtsConfig.attributeBonus(bonus.id, bonus.operation,
                    bonus.phase1, bonus.phase2, bonus.phase3));
        }
        for (MidnightThoughtsConfig.EffectBonus bonus : source.effects) {
            MidnightThoughtsConfig.EffectBonus effect = new MidnightThoughtsConfig.EffectBonus();
            effect.id = bonus.id;
            effect.phase1 = bonus.phase1;
            effect.phase2 = bonus.phase2;
            effect.phase3 = bonus.phase3;
            level.effects.add(effect);
        }
        return level;
    }
}
