package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

class IdField extends StyledEditBox {
    private static IdField active;

    private final List<String> ids;
    private final Function<String, Component> names;
    private final Map<String, String> shownNames = new HashMap<>();
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();
    private String query;
    private List<String> found = List.of();
    private final SuggestionCursor cursor = new SuggestionCursor();
    private int focusedY;

    IdField(int width, Component name, List<String> ids, Function<String, Component> names, String value,
            Consumer<String> setter) {
        super(width, name);
        this.ids = ids;
        this.names = names;
        setValue(value);
        setResponder(text -> {
            cursor.reset();
            setter.accept(text);
            setInvalid(unknown());
        });
        setInvalid(unknown());
    }

    static IdField active() {
        return active;
    }

    static String normalize(String id) {
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }

    boolean unknown() {
        return !ids.contains(normalize(getValue()));
    }

    String name(String id) {
        return shownNames.computeIfAbsent(id, key -> names.apply(key).getString());
    }

    List<String> suggestions() {
        if (!editable()) return List.of();
        String value = getValue();
        if (value.equals(query)) return found;
        query = value;
        found = matching(ids, this::name, value);
        return found;
    }

    static List<String> matching(List<String> ids, Function<String, String> name, String value) {
        String search = value.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String id : ids) {
            if (id.equals(search)) continue;
            if (search.isEmpty() || id.contains(search) || name.apply(id).toLowerCase(Locale.ROOT).contains(search)) {
                matches.add(id);
            }
        }
        return matches;
    }

    int scroll(int total, int visible) {
        return cursor.scroll(total, visible);
    }

    void scrollBy(int delta) {
        cursor.scrollBy(delta);
    }

    int selected() {
        return cursor.selected(suggestions().size());
    }

    void moveSelection(int delta) {
        cursor.move(delta, suggestions().size());
    }

    void acceptSelected() {
        List<String> shown = suggestions();
        if (!shown.isEmpty()) accept(shown.get(cursor.selected(shown.size())));
    }

    void accept(String id) {
        setValue(id);
        moveCursorToEnd(false);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        focusedY = getY();
        if (focused) active = this;
        else if (active == this) active = null;
    }

    boolean moved() {
        return getY() != focusedY;
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        releaseSelection();
        if (isFocused() || unknown()) {
            super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            return;
        }
        Font font = Minecraft.getInstance().font;
        float shown = ConfigStyle.textAlpha(editable(), alpha);
        background(graphics, shown);
        fit.update(font, name(getValue()), getWidth() - PADDING * 2);
        ConfigStyle.text(graphics, font, fit.text(), getX() + PADDING, getY() + (getHeight() - font.lineHeight) / 2 + 1,
                ConfigStyle.TEXT, shown);
    }
}
