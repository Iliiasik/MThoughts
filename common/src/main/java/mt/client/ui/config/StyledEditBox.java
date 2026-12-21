package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import mt.mixin.EditBoxAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;
import java.util.function.Predicate;

class StyledEditBox extends EditBox {
    static final int ERROR = 0xFF7A7A;

    static final int PADDING = 4;

    private boolean invalid;
    private boolean editable = true;
    private boolean flat;
    private Predicate<String> filter = _ -> true;

    StyledEditBox(int width, Component name) {
        super(Minecraft.getInstance().font, 0, 0, width, ConfigStyle.FIELD_HEIGHT, name);
        setBordered(false);
        setMaxLength(256);
    }

    void setFlat() {
        flat = true;
    }

    void background(GuiGraphicsExtractor graphics, float shown) {
        if (!flat) {
            ConfigStyle.panel(graphics, ConfigStyle.field(editable && (isFocused() || isHovered())),
                    getX(), getY(), getWidth(), getHeight(), shown);
            return;
        }
        if (isFocused()) {
            graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), ConfigStyle.argb(ConfigStyle.TEXT, shown * 0.08f));
            graphics.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(),
                    ConfigStyle.argb(ConfigStyle.TEXT_ACCENT, shown));
        } else if (isHovered() && editable) {
            graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), ConfigStyle.argb(ConfigStyle.TEXT, shown * 0.05f));
        }
    }

    void setInvalid(boolean invalid) {
        this.invalid = invalid;
    }

    boolean editable() {
        return editable;
    }

    @Override
    public void setEditable(boolean editable) {
        super.setEditable(editable);
        this.editable = editable;
    }

    @Override
    public void setResponder(@NotNull Consumer<String> responder) {
        String[] reported = {getValue()};
        super.setResponder(value -> {
            if (value.equals(reported[0])) return;
            reported[0] = value;
            responder.accept(value);
        });
    }

    @Override
    public int getInnerWidth() {
        return getWidth() - PADDING * 2;
    }

    public void setFilter(Predicate<String> filter) {
        this.filter = filter;
    }

    @Override
    public void insertText(@NotNull String input) {
        String value = getValue();
        int cursor = getCursorPosition();
        int highlight = accessor().midnightthoughts$getHighlightPos();
        String result = new StringBuilder(value)
                .replace(Math.min(cursor, highlight), Math.max(cursor, highlight), StringUtil.filterText(input)).toString();
        if (filter.test(result)) super.insertText(input);
    }

    @Override
    public void deleteCharsToPos(int pos) {
        int cursor = getCursorPosition();
        if (accessor().midnightthoughts$getHighlightPos() == cursor) {
            String value = getValue();
            int start = Math.min(pos, cursor);
            int end = Math.max(pos, cursor);
            if (!filter.test(value.substring(0, start) + value.substring(Math.min(end, value.length())))) return;
        }
        super.deleteCharsToPos(pos);
    }

    @Override
    public void onClick(@NotNull MouseButtonEvent event, boolean doubleClick) {
        super.onClick(shifted(event), doubleClick);
    }

    @Override
    protected void onDrag(@NotNull MouseButtonEvent event, double dragX, double dragY) {
        super.onDrag(shifted(event), dragX, dragY);
    }

    private static MouseButtonEvent shifted(MouseButtonEvent event) {
        return new MouseButtonEvent(event.x() - PADDING, event.y(), event.buttonInfo());
    }

    void releaseSelection() {
        if (!isFocused() && accessor().midnightthoughts$getHighlightPos() != getCursorPosition()) {
            setHighlightPos(getCursorPosition());
        }
    }

    private EditBoxAccessor accessor() {
        return (EditBoxAccessor) this;
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        releaseSelection();
        float shown = ConfigStyle.textAlpha(editable, alpha);
        background(graphics, shown);
        setTextColor(ConfigStyle.argb(invalid ? ERROR : ConfigStyle.TEXT, shown));
        setTextColorUneditable(ConfigStyle.argb(ConfigStyle.TEXT, shown));
        if (RenderUtils.alphaByte(shown) < RenderUtils.MIN_FONT_ALPHA) return;
        graphics.enableScissor(getX() + PADDING, getY(), getX() + getWidth() - PADDING, getY() + getHeight());
        graphics.pose().pushMatrix();
        graphics.pose().translate(PADDING, (getHeight() - 8) / 2.0f);
        super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popMatrix();
        graphics.disableScissor();
    }
}
