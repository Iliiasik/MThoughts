package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import mt.common.SupportedLanguages;
import mt.common.UserSlide;
import mt.config.MidnightThoughtsConfig;
import mt.server.UserContentInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SlidesEditor {
    private static final String KEY = "screen.midnightthoughts.config.editor.";
    private static final int SELECTOR_WIDTH = 150;
    private static final int BUTTON_WIDTH = 60;
    private static final int TEXT_HEIGHT = 64;
    private static final int BLOCK_GAP = 8;
    private static final int WEIGHT_MIN = 1;
    private static final int WEIGHT_STEPS = 100;
    private static final String SPECIAL = "special";
    private static final String CHANCE = "special_slide_chance";

    private String language = SupportedLanguages.fromLocale(
            Minecraft.getInstance().getLanguageManager().getSelected());
    private String category = UserContentInitializer.CATEGORIES.getFirst();
    private int selected = -1;
    private String draft = "";
    private float draftRarity = UserSlide.DEFAULT_RARITY;

    static Component languageName(String code) {
        LanguageInfo info = Minecraft.getInstance().getLanguageManager().getLanguage(code);
        return info == null ? Component.literal(code) : Component.literal(info.name());
    }

    void build(ConfigView view, ConfigView.Area area, ConfigView.Host host) {
        Font font = Minecraft.getInstance().font;
        boolean editable = host.canEdit();
        List<UserSlide> entries = host.draft().slides(language, category);
        if (selected >= entries.size()) selected = -1;

        ScrollPage page = new ScrollPage(area.left(), area.top(), area.right() + ScrollPage.GUTTER, area.bottom());
        int width = page.contentWidth();
        view.lists.add(page);
        int row = PageKit.OPTION_HEIGHT;

        Dropdown<String> languages = new Dropdown<>(SELECTOR_WIDTH, ConfigStyle.FIELD_HEIGHT, text("language"),
                SupportedLanguages.codes(), language, SlidesEditor::languageName, value -> {
                    language = value;
                    selected = -1;
                }, host::rebuild);
        PageKit.option(page.block(row), width, text("language"), text("slides.language.description"), true, languages);

        Dropdown<String> categories = new Dropdown<>(SELECTOR_WIDTH, ConfigStyle.FIELD_HEIGHT, text("category"),
                UserContentInitializer.CATEGORIES, category, value -> text("category." + value), value -> {
                    category = value;
                    selected = -1;
                }, host::rebuild);
        PageKit.option(page.block(row), width, text("category"), text("category.description"), true, categories);

        if (SPECIAL.equals(category)) {
            MidnightThoughtsConfig.SleepOverlaySettings overlay = host.draft().config.getSleepOverlay();
            ValueSlider chance = new ValueSlider(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT, option(CHANCE),
                    0, 100, Math.round(overlay.specialSlideChance * 100f),
                    value -> Component.translatable(ConfigOptions.PERCENT_KEY, value),
                    value -> overlay.specialSlideChance = value / 100f, host::changed);
            chance.active = editable;
            PageKit.option(page.block(row), width, option(CHANCE), option(CHANCE + ".tooltip"), true, chance);
        }

        List<Integer> indices = new ArrayList<>();
        indices.add(-1);
        for (int i = 0; i < entries.size(); i++) indices.add(i);
        Dropdown<Integer> slides = new Dropdown<>(SELECTOR_WIDTH, ConfigStyle.FIELD_HEIGHT, text("slide"), indices, selected,
                index -> index < 0 ? text("slide.none") : Component.literal(label(font, entries.get(index).text())),
                value -> selected = value, host::rebuild);
        StyledButton delete = new StyledButton(0, 0, BUTTON_WIDTH, ConfigStyle.FIELD_HEIGHT, text("delete"), b -> {
            entries.remove(selected);
            selected = -1;
            host.changed();
            host.rebuild();
            host.announce();
        });
        delete.active = editable && selected >= 0;
        PageKit.option(page.block(row), width, text("slide"), text("slide.description"), false, slides, delete);

        if (!editable && selected < 0) return;
        PageKit.section(page.block(PageKit.SECTION_HEIGHT), text("slide.text"));
        int index = selected;
        ValueSlider weight = weightSlider(entries, index, host, editable);
        PageKit.option(page.block(row), width, text("slide.weight"), text("slide.weight.description"), false, weight);
        ScrollPage.Block editor = page.block(TEXT_HEIGHT + ConfigStyle.FIELD_HEIGHT + BLOCK_GAP * 2);
        StyledTextArea textArea = new StyledTextArea(width, TEXT_HEIGHT, text("slide.placeholder"), text("text"));
        String current = selected >= 0 ? ChatFormatting.stripFormatting(entries.get(selected).text()) : draft;
        int limit = UserContentInitializer.MAX_ENTRY_LENGTH;
        textArea.setCharacterLimit(limit);
        textArea.setValue(current == null ? "" : current);
        textArea.setEditable(editable);
        StyledButton add = new StyledButton(0, 0, BUTTON_WIDTH, ConfigStyle.FIELD_HEIGHT, text("add"), b -> {
            entries.add(new UserSlide(draft.strip(), draftRarity));
            draft = "";
            host.changed();
            host.rebuild();
            host.announce();
        });
        add.active = selected < 0 && !draft.isBlank();
        textArea.setValueListener(value -> {
            if (index >= 0) {
                entries.set(index, new UserSlide(value, entries.get(index).rarity()));
                host.changed();
            } else {
                draft = value;
                add.active = !draft.isBlank();
            }
        });
        editor.add(textArea, 0, 0);
        editor.paint(TEXT_HEIGHT + BLOCK_GAP, (graphics, x, y, w, alpha, mouseX, mouseY) -> {
            String counter = textArea.getValue().length() + " / " + limit;
            ConfigStyle.text(graphics, font, counter, x, y + (ConfigStyle.FIELD_HEIGHT - font.lineHeight) / 2 + 1,
                    ConfigStyle.TEXT, alpha * ConfigStyle.QUIET);
        });
        if (selected < 0) editor.add(add, width - BUTTON_WIDTH, TEXT_HEIGHT + BLOCK_GAP);
    }

    private ValueSlider weightSlider(List<UserSlide> entries, int index, ConfigView.Host host, boolean editable) {
        float rarity = index >= 0 ? entries.get(index).rarity() : draftRarity;
        ValueSlider weight = new ValueSlider(PageKit.CONTROL_WIDTH, ConfigStyle.FIELD_HEIGHT, text("slide.weight"),
                WEIGHT_MIN, WEIGHT_STEPS, Math.round(rarity * WEIGHT_STEPS),
                value -> Component.literal(String.format(Locale.ROOT, "%.2f", value / (float) WEIGHT_STEPS)), value -> {
                    if (index >= 0) {
                        entries.set(index, new UserSlide(entries.get(index).text(), value / (float) WEIGHT_STEPS));
                    } else {
                        draftRarity = value / (float) WEIGHT_STEPS;
                    }
                }, () -> {
                    if (index >= 0) host.changed();
                });
        weight.active = editable;
        return weight;
    }

    private static Component text(String key) {
        return Component.translatable(KEY + key);
    }

    private static Component option(String key) {
        return Component.translatable(ConfigOptions.OPTION_PREFIX + key);
    }

    private static String label(Font font, String stored) {
        String plain = ChatFormatting.stripFormatting(stored);
        String shown = plain == null || plain.isBlank() ? text("slide.blank").getString() : plain.replace('\n', ' ');
        return RenderUtils.truncateWithEllipsis(font, shown, SELECTOR_WIDTH - 24);
    }
}
