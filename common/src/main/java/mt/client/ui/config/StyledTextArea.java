package mt.client.ui.config;

import com.mojang.blaze3d.platform.InputConstants;
import mt.client.ui.engine.RenderUtils;
import mt.mixin.MultiLineEditBoxAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;

class StyledTextArea extends MultiLineEditBox {
    private static final float VISIBLE_ALPHA = 0.6f;
    private static final Set<Integer> READ_ONLY_KEYS = Set.of(InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT,
            InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_HOME, InputConstants.KEY_END,
            InputConstants.KEY_PAGEUP, InputConstants.KEY_PAGEDOWN);

    private final List<FormattedCharSequence> placeholder;
    private boolean editable = true;

    StyledTextArea(int width, int height, Component placeholder, Component name) {
        super(Minecraft.getInstance().font, 0, 0, width, height, Component.empty(), name);
        this.placeholder = Minecraft.getInstance().font.split(placeholder, width - totalInnerPadding());
    }

    private boolean hasText() {
        return !getValue().isEmpty() || isFocused();
    }

    void setEditable(boolean editable) {
        this.editable = editable;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return editable && super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editable || Screen.isCopy(keyCode) || Screen.isSelectAll(keyCode) || READ_ONLY_KEYS.contains(keyCode)) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (handled && button == 0 && withinContentAreaPoint(mouseX, mouseY)) {
            accessor().midnightthoughts$getTextField().setSelecting(Screen.hasShiftDown());
            accessor().midnightthoughts$seekCursorScreen(mouseX, mouseY);
            accessor().midnightthoughts$setFrame(0);
        }
        return handled;
    }

    private MultiLineEditBoxAccessor accessor() {
        return (MultiLineEditBoxAccessor) this;
    }

    @Override
    public void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!isFocused()) releaseSelection();
        if (alpha < VISIBLE_ALPHA && hasText()) {
            renderBackground(graphics);
            return;
        }
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }

    private void releaseSelection() {
        MultilineTextField field = accessor().midnightthoughts$getTextField();
        if (!field.hasSelection()) return;
        field.setSelecting(false);
        field.seekCursor(Whence.ABSOLUTE, field.cursor());
    }

    @Override
    protected void renderContents(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (hasText()) {
            super.renderContents(graphics, mouseX, mouseY, partialTick);
            return;
        }
        Font font = Minecraft.getInstance().font;
        int top = getY() + (getHeight() - placeholder.size() * font.lineHeight) / 2 + 1;
        for (int i = 0; i < placeholder.size(); i++) {
            FormattedCharSequence line = placeholder.get(i);
            ConfigStyle.text(graphics, font, line, RenderUtils.centeredX(getX(), getWidth(), font.width(line)), top + i * font.lineHeight,
                    alpha * ConfigStyle.QUIET);
        }
    }

    @Override
    protected void renderDecorations(@NotNull GuiGraphics graphics) {
    }

    @Override
    protected void renderBackground(@NotNull GuiGraphics graphics) {
        ConfigStyle.panel(graphics, ConfigStyle.field(editable && (isFocused() || isHovered())),
                getX(), getY(), getWidth(), getHeight(), ConfigStyle.textAlpha(editable, alpha));
    }
}
