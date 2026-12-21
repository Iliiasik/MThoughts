package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

class Dropdown<T> extends AbstractButton {
    private static final int ROW = 14;
    private static final int MAX_ROWS = 9;
    private static final int PADDING = 6;
    private static final float FLIP_MS = 150.0f;

    private static Dropdown<?> open;

    private final Component name;
    private final List<T> values;
    private final Function<T, Component> label;
    private final Consumer<T> setter;
    private final Runnable changed;
    private int index;
    private int scroll;
    private boolean centred;
    private int openedY;
    private final Reveal flip = new Reveal(() -> open == this, FLIP_MS);
    private String[] rowCache;
    private int rowRoom;
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();

    Dropdown(int width, int height, Component name, List<T> values, T current,
            Function<T, Component> label, Consumer<T> setter, Runnable changed) {
        super(0, 0, width, height, Component.empty());
        this.name = name;
        this.values = values;
        this.label = label;
        this.setter = setter;
        this.changed = changed;
        this.index = Math.max(0, values.indexOf(current));
        setMessage(label.apply(values.get(index)));
    }

    static Dropdown<?> open() {
        return open;
    }

    static void close() {
        open = null;
    }

    @Override
    public void onPress(@NotNull InputWithModifiers input) {
        if (open == this) {
            open = null;
            return;
        }
        open = this;
        rowCache = null;
        centred = false;
        openedY = getY();
    }

    boolean moved() {
        return getY() != openedY;
    }

    private int rows(ScrollPage page) {
        int room = page.popupRoom(getY(), getY() + getHeight()) / ROW;
        return Mth.clamp(room, 1, Math.min(values.size(), MAX_ROWS));
    }

    private int layout(ScrollPage page) {
        int rows = rows(page);
        if (!centred) {
            scroll = index - rows / 2;
            centred = true;
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, values.size() - rows));
        return rows;
    }

    private int listTop(int rows, ScrollPage page) {
        return page.popupTop(getY(), getY() + getHeight(), rows * ROW);
    }

    private boolean outside(double mouseX, double mouseY, int rows, int top) {
        return mouseX < getX() || mouseX >= getX() + getWidth() || mouseY < top || mouseY >= top + rows * ROW;
    }

    private String rowText(Font font, int value, int room) {
        if (rowCache == null || rowRoom != room) {
            rowCache = new String[values.size()];
            rowRoom = room;
        }
        if (rowCache[value] == null) {
            rowCache[value] = RenderUtils.truncateWithEllipsis(font, label.apply(values.get(value)).getString(), room);
        }
        return rowCache[value];
    }

    void refresh() {
        setMessage(label.apply(values.get(index)));
    }

    boolean outsideList(double mouseX, double mouseY, ScrollPage page) {
        int rows = layout(page);
        return outside(mouseX, mouseY, rows, listTop(rows, page));
    }

    void renderList(GuiGraphicsExtractor graphics, int mouseX, int mouseY, ScrollPage page) {
        Font font = Minecraft.getInstance().font;
        int rows = layout(page);
        int maxScroll = values.size() - rows;
        int top = listTop(rows, page);
        int x = getX();
        int w = getWidth();
        graphics.pose().pushMatrix();
        ConfigStyle.panel(graphics, ConfigStyle.BUTTON, x, top, w, rows * ROW, 1.0f);
        int rowRight = maxScroll > 0 ? x + w - 5 : x + w - 1;
        for (int i = 0; i < rows; i++) {
            int value = scroll + i;
            int rowY = top + i * ROW;
            boolean over = mouseX >= x && mouseX < x + w && mouseY >= rowY && mouseY < rowY + ROW;
            if (over || value == index) {
                graphics.fill(x + 1, rowY + 1, rowRight, rowY + ROW - 1,
                        ConfigStyle.argb(ConfigStyle.TEXT, over ? 0.18f : 0.08f));
            }
            ConfigStyle.text(graphics, font, rowText(font, value, w - PADDING * 2), x + PADDING, rowY + (ROW - font.lineHeight) / 2 + 1,
                    value == index ? ConfigStyle.TEXT_ACCENT : ConfigStyle.TEXT, 1.0f);
        }
        if (maxScroll > 0) {
            int track = rows * ROW - 2;
            int thumb = Math.max(8, track * rows / values.size());
            int thumbY = top + 1 + (track - thumb) * scroll / maxScroll;
            graphics.fill(x + w - 3, thumbY, x + w - 1, thumbY + thumb, ConfigStyle.argb(ConfigStyle.TEXT, 0.5f));
        }
        graphics.pose().popMatrix();
    }

    boolean clickList(double mouseX, double mouseY, ScrollPage page) {
        int rows = layout(page);
        int top = listTop(rows, page);
        if (outside(mouseX, mouseY, rows, top)) return false;
        int value = scroll + (int) ((mouseY - top) / ROW);
        open = null;
        if (value != index && value < values.size()) {
            index = value;
            setter.accept(values.get(index));
            setMessage(label.apply(values.get(index)));
            changed.run();
        }
        return true;
    }

    boolean scrollList(double mouseX, double mouseY, double delta, ScrollPage page) {
        int rows = layout(page);
        if (outside(mouseX, mouseY, rows, listTop(rows, page))) return false;
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, values.size() - rows);
        return true;
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        float shown = ConfigStyle.textAlpha(active, alpha);
        ConfigStyle.button(graphics, getX(), getY(), getWidth(), getHeight(),
                open == this || ConfigStyle.highlighted(this), active, alpha);
        float arrowWidth = ConfigStyle.pixelWidth(ConfigStyle.DROP_WIDTH, 1.0f);
        float arrowHeight = ConfigStyle.pixelWidth(ConfigStyle.DROP_HEIGHT, 1.0f);
        fit.update(font, getMessage(), getWidth() - PADDING * 3 - Math.round(arrowWidth));
        int textY = getY() + (getHeight() - font.lineHeight) / 2 + 1;
        ConfigStyle.text(graphics, font, fit.text(), getX() + PADDING, textY, ConfigStyle.TEXT, shown);
        float arrowX = getX() + getWidth() - PADDING - arrowWidth;
        float centerY = getY() + getHeight() / 2.0f;
        graphics.pose().pushMatrix();
        graphics.pose().translate(0, centerY);
        float turn = (float) flip.getAsDouble();
        graphics.pose().scale(1.0f, Math.abs(1.0f - 2.0f * turn));
        graphics.pose().translate(0, -centerY);
        ConfigStyle.pixelArt(graphics, ConfigStyle.DROP, arrowX, centerY - arrowHeight / 2.0f,
                ConfigStyle.DROP_WIDTH, ConfigStyle.DROP_HEIGHT, 1.0f, shown, turn > 0.5f);
        graphics.pose().popMatrix();
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(name, getMessage()));
    }
}
