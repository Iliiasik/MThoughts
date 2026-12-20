package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import mt.mixin.EditBoxAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

class StyledEditBox extends EditBox {
    static final int ERROR = 0xFF7A7A;

    static final int PADDING = 4;

    private boolean invalid;
    private boolean editable = true;
    private boolean flat;
    private int anchor;

    StyledEditBox(int width, Component name) {
        super(Minecraft.getInstance().font, 0, 0, width, ConfigStyle.FIELD_HEIGHT, name);
        setBordered(false);
        setMaxLength(256);
    }

    void setFlat() {
        flat = true;
    }

    void background(GuiGraphics graphics, float shown) {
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

    @Override
    public void onClick(double mouseX, double mouseY) {
        boolean extend = Screen.hasShiftDown();
        accessor().midnightthoughts$setShiftPressed(extend);
        super.onClick(mouseX - PADDING, mouseY);
        anchor = extend ? accessor().midnightthoughts$getHighlightPos() : getCursorPosition();
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        super.onClick(mouseX - PADDING, mouseY);
        setHighlightPos(anchor);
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
    public void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        releaseSelection();
        float shown = ConfigStyle.textAlpha(editable, alpha);
        background(graphics, shown);
        setTextColor(ConfigStyle.argb(invalid ? ERROR : ConfigStyle.TEXT, shown));
        setTextColorUneditable(ConfigStyle.argb(ConfigStyle.TEXT, shown));
        if (RenderUtils.alphaByte(shown) < RenderUtils.MIN_FONT_ALPHA) return;
        graphics.enableScissor(getX() + PADDING, getY(), getX() + getWidth() - PADDING, getY() + getHeight());
        graphics.pose().pushPose();
        graphics.pose().translate(PADDING, (getHeight() - 8) / 2.0f, 0);
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        graphics.pose().popPose();
        graphics.disableScissor();
    }
}
