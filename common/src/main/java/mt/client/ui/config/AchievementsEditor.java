package mt.client.ui.config;

import mt.common.LocalizedText;
import mt.common.SupportedLanguages;
import mt.server.AchievementDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

final class AchievementsEditor {
    private static final String KEY = "screen.midnightthoughts.config.editor.";
    private static final String STAT_KEY = "midnightthoughts.summary.table.";
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final String[] STATS = {"deaths", "mobs", "blocks", "distance", "jumps", "damage"};
    private static final int MAX_VALUE = 1_000_000_000;
    private static final int SELECTOR_WIDTH = 150;
    private static final int BUTTON_WIDTH = 60;
    private static final int FIELD_WIDTH = 180;
    private static final int STAT_WIDTH = 120;
    private static final int MODE_PADDING = 12;
    private static final int VALUE_WIDTH = 64;
    private static final int MAX_NAME = 48;
    private static final int MAX_TOOLTIP = 160;

    private String language = LocalizedText.ALL;
    private int selected = -1;

    static Component firstProblem(List<AchievementDefinition> achievements) {
        for (AchievementDefinition def : achievements) {
            String problem = problem(def, achievements);
            if (problem != null) {
                String name = def.name == null || def.name.isBlank() ? def.id : def.name.get(LocalizedText.ALL);
                return Component.translatable(KEY + "error.achievement", name == null ? "" : name,
                        Component.translatable(KEY + problem));
            }
        }
        return null;
    }

    private static String problem(AchievementDefinition def, List<AchievementDefinition> all) {
        if (def.id == null || !ID.matcher(def.id).matches()) return "error.id";
        for (AchievementDefinition other : all) {
            if (other != def && def.id.equals(other.id)) return "error.duplicate";
        }
        if (def.name == null || def.name.isBlank()) return "error.name";
        if (!hasCondition(def.conditions)) return "error.conditions";
        for (int i = 0; i < STATS.length; i++) {
            Integer[] values = read(def.conditions, i);
            if (values[1] != null && values[2] != null && values[1] > values[2]) return "error.range";
        }
        return null;
    }

    private static boolean hasCondition(AchievementDefinition.Conditions c) {
        if (c == null) return false;
        for (int i = 0; i < STATS.length; i++) {
            for (Integer value : read(c, i)) {
                if (value != null) return true;
            }
        }
        return false;
    }

    private static Integer[] read(AchievementDefinition.Conditions c, int stat) {
        return switch (stat) {
            case 0 -> new Integer[]{c.deathsEq, c.deathsMin, c.deathsMax};
            case 1 -> new Integer[]{c.mobsKilledEq, c.mobsKilledMin, c.mobsKilledMax};
            case 2 -> new Integer[]{c.blocksDestroyedEq, c.blocksDestroyedMin, c.blocksDestroyedMax};
            case 3 -> new Integer[]{c.distanceWalkedEq, c.distanceWalkedMin, c.distanceWalkedMax};
            case 4 -> new Integer[]{c.jumpsEq, c.jumpsMin, c.jumpsMax};
            default -> new Integer[]{c.damageDealtEq, c.damageDealtMin, c.damageDealtMax};
        };
    }

    private static void write(AchievementDefinition.Conditions c, int stat, Integer eq, Integer min, Integer max) {
        switch (stat) {
            case 0 -> {
                c.deathsEq = eq;
                c.deathsMin = min;
                c.deathsMax = max;
            }
            case 1 -> {
                c.mobsKilledEq = eq;
                c.mobsKilledMin = min;
                c.mobsKilledMax = max;
            }
            case 2 -> {
                c.blocksDestroyedEq = eq;
                c.blocksDestroyedMin = min;
                c.blocksDestroyedMax = max;
            }
            case 3 -> {
                c.distanceWalkedEq = eq;
                c.distanceWalkedMin = min;
                c.distanceWalkedMax = max;
            }
            case 4 -> {
                c.jumpsEq = eq;
                c.jumpsMin = min;
                c.jumpsMax = max;
            }
            default -> {
                c.damageDealtEq = eq;
                c.damageDealtMin = min;
                c.damageDealtMax = max;
            }
        }
    }

    private static Mode mode(Integer[] values) {
        if (values[0] != null) return Mode.EQ;
        if (values[1] != null && values[2] != null) return Mode.RANGE;
        if (values[1] != null) return Mode.MIN;
        if (values[2] != null) return Mode.MAX;
        return Mode.ANY;
    }

    private static List<String> languages() {
        List<String> languages = new ArrayList<>();
        languages.add(LocalizedText.ALL);
        languages.addAll(SupportedLanguages.codes());
        return languages;
    }

    private static Component languageName(String code) {
        return code.isEmpty() ? Component.translatable(KEY + "all_languages") : SlidesEditor.languageName(code);
    }

    void build(ConfigView view, ConfigView.Area area, ConfigView.Host host) {
        boolean editable = host.canEdit();
        List<AchievementDefinition> all = host.draft().achievements;
        if (selected >= all.size()) selected = all.size() - 1;
        if (selected < 0 && !all.isEmpty()) selected = 0;

        ScrollPage page = new ScrollPage(area.left(), area.top(), area.right() + ScrollPage.GUTTER, area.bottom());
        int width = page.contentWidth();
        view.lists.add(page);

        Dropdown<String> languageSelector = new Dropdown<>(SELECTOR_WIDTH, ConfigStyle.FIELD_HEIGHT, text("language"),
                languages(), language, AchievementsEditor::languageName, value -> language = value, host::rebuild);
        PageKit.option(page.block(PageKit.OPTION_HEIGHT), width, text("language"), text("language.description"), true,
                languageSelector);

        StyledButton add = new StyledButton(0, 0, BUTTON_WIDTH, ConfigStyle.FIELD_HEIGHT, text("add"), b -> {
            all.add(created(all));
            selected = all.size() - 1;
            host.changed();
            host.rebuild();
            host.announce();
        });
        add.active = editable;
        int row = PageKit.OPTION_HEIGHT;
        if (selected < 0) {
            PageKit.option(page.block(row), width, text("achievement"), text("achievement.description"), false, add);
            PageKit.empty(page.block(PageKit.ROW + 8), 8, text("achievements.empty"));
            return;
        }

        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) indices.add(i);
        Dropdown<Integer> achievement = new Dropdown<>(SELECTOR_WIDTH, ConfigStyle.FIELD_HEIGHT, text("achievement"),
                indices, selected, index -> Component.literal(displayName(all.get(index))), value -> selected = value,
                host::rebuild);
        StyledButton delete = new StyledButton(0, 0, BUTTON_WIDTH, ConfigStyle.FIELD_HEIGHT, text("delete"), b -> {
            all.remove(selected);
            selected--;
            host.changed();
            host.rebuild();
            host.announce();
        });
        delete.active = editable;
        PageKit.option(page.block(row), width, text("achievement"), text("achievement.description"), true,
                achievement, add, delete);

        AchievementDefinition def = all.get(selected);
        if (def.conditions == null && editable) def.conditions = new AchievementDefinition.Conditions();
        AchievementDefinition.Conditions conditions = def.conditions != null
                ? def.conditions : new AchievementDefinition.Conditions();

        StyledEditBox id = new StyledEditBox(FIELD_WIDTH, text("id"));
        id.setMaxLength(64);
        id.setFilter(value -> value.isEmpty() || ID.matcher(value).matches());
        id.setValue(def.id == null ? "" : def.id);
        id.setEditable(editable);
        id.setResponder(value -> {
            def.id = value;
            host.changed();
        });
        PageKit.option(page.block(row), width, text("id"), text("id.description"), true, id);
        PageKit.option(page.block(row), width, text("name"), text("name.description"), true,
                localized("name", def.name, editable, value -> def.name = value, host));
        PageKit.option(page.block(row), width, text("tooltip"), text("tooltip.description"), false,
                localized("tooltip", def.tooltip, editable, value -> def.tooltip = value, host));

        ScrollPage.Block conditionsBlock = page.block(8 + PageKit.ROW * (STATS.length + 1) + 8);
        int y = 8;
        int modeWidth = modeWidth();
        PageKit.Table table = PageKit.table(width, new int[]{STAT_WIDTH, modeWidth, VALUE_WIDTH, VALUE_WIDTH}, false);
        int statWidth = table.widths()[0];
        PageKit.tableRow(conditionsBlock, y, table, true, false);
        y = PageKit.columns(conditionsBlock, y, table, PageKit.head(statWidth, text("condition.stat")),
                PageKit.head(modeWidth, text("condition.mode")), PageKit.head(VALUE_WIDTH, text("condition.value")),
                PageKit.head(VALUE_WIDTH, text("condition.max")));
        for (int i = 0; i < STATS.length; i++) {
            PageKit.tableRow(conditionsBlock, y, table, false, i % 2 == 1);
            y = condition(conditionsBlock, y, table, conditions, i, editable, host);
        }
    }

    private String displayName(AchievementDefinition def) {
        String name = def.name == null || def.name.isBlank() ? def.id : def.name.get(language);
        return name == null || name.isBlank() ? "..." : name;
    }

    private static Component text(String key) {
        return Component.translatable(KEY + key);
    }

    private static AchievementDefinition created(List<AchievementDefinition> all) {
        AchievementDefinition def = new AchievementDefinition();
        int number = all.size() + 1;
        String id = "achievement_" + number;
        while (taken(all, id)) id = "achievement_" + ++number;
        def.id = id;
        def.name = LocalizedText.of(id);
        def.conditions = new AchievementDefinition.Conditions();
        def.conditions.deathsEq = 0;
        return def;
    }

    private static boolean taken(List<AchievementDefinition> all, String id) {
        for (AchievementDefinition def : all) {
            if (id.equals(def.id)) return true;
        }
        return false;
    }

    private StyledEditBox localized(String key, LocalizedText current, boolean editable,
                                    Consumer<LocalizedText> setter, ConfigView.Host host) {
        LocalizedText[] value = {current == null ? LocalizedText.of(Map.of()) : current};
        StyledEditBox box = new StyledEditBox(FIELD_WIDTH, text(key));
        box.setMaxLength("name".equals(key) ? MAX_NAME : MAX_TOOLTIP);
        box.setValue(value[0].values().getOrDefault(language, ""));
        String fallback = value[0].get(language);
        if (!fallback.isEmpty()) box.setHint(Component.literal(fallback));
        box.setEditable(editable);
        box.setResponder(text -> {
            value[0] = value[0].with(language, text);
            setter.accept(value[0].values().isEmpty() ? null : value[0]);
            host.changed();
        });
        return box;
    }

    private static int condition(ScrollPage.Block page, int y, PageKit.Table table, AchievementDefinition.Conditions c, int stat,
                                 boolean editable, ConfigView.Host host) {
        Integer[] values = read(c, stat);
        Mode mode = mode(values);
        Component label = Component.translatable(STAT_KEY + STATS[stat]);
        CycleSelector<Mode> selector = new CycleSelector<>(table.widths()[1], ConfigStyle.FIELD_HEIGHT, label,
                List.of(Mode.values()), mode, Mode::label, next -> {
                    int base = firstSet(values);
                    switch (next) {
                        case ANY -> write(c, stat, null, null, null);
                        case EQ -> write(c, stat, base, null, null);
                        case MIN -> write(c, stat, null, base, null);
                        case MAX -> write(c, stat, null, null, base);
                        case RANGE -> write(c, stat, null, base, Math.max(base, values[2] == null ? base : values[2]));
                    }
                }, () -> {
                    host.changed();
                    host.rebuild();
                });
        selector.active = editable;
        selector.setFlat();
        StyledLabel name = new StyledLabel(table.widths()[0], label, 1.0f);
        return switch (mode) {
            case ANY -> PageKit.columns(page, y, table, name, selector, null, null);
            case EQ -> PageKit.columns(page, y, table, name, selector,
                    number(label, values[0], editable, v -> write(c, stat, v, null, null), host), null);
            case MIN -> PageKit.columns(page, y, table, name, selector,
                    number(label, values[1], editable, v -> write(c, stat, null, v, null), host), null);
            case MAX -> PageKit.columns(page, y, table, name, selector,
                    number(label, values[2], editable, v -> write(c, stat, null, null, v), host), null);
            case RANGE -> {
                int[] range = {values[1], values[2]};
                yield PageKit.columns(page, y, table, name, selector,
                        number(label, range[0], editable, v -> {
                            range[0] = v;
                            write(c, stat, null, range[0], range[1]);
                        }, host),
                        number(label, range[1], editable, v -> {
                            range[1] = v;
                            write(c, stat, null, range[0], range[1]);
                        }, host));
            }
        };
    }

    private static int modeWidth() {
        Font font = Minecraft.getInstance().font;
        int widest = font.width(text("condition.mode"));
        for (Mode mode : Mode.values()) widest = Math.max(widest, font.width(mode.label()));
        return widest + MODE_PADDING;
    }

    private static int firstSet(Integer[] values) {
        for (Integer value : values) {
            if (value != null) return value;
        }
        return 0;
    }

    private static NumberField number(Component label, int value, boolean editable,
                                      IntConsumer setter, ConfigView.Host host) {
        NumberField field = NumberField.ofInt(VALUE_WIDTH, label, value, 0, MAX_VALUE, null, setter, host);
        field.setEditable(editable);
        field.setFlat();
        return field;
    }

    private enum Mode {
        ANY, EQ, MIN, MAX, RANGE;

        Component label() {
            return switch (this) {
                case ANY -> Component.translatable(KEY + "condition.any");
                case EQ -> Component.literal("=");
                case MIN -> Component.literal("≥");
                case MAX -> Component.literal("≤");
                case RANGE -> Component.translatable(KEY + "condition.range");
            };
        }
    }
}
