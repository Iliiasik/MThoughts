package mt.client.ui.config;

import com.mojang.blaze3d.platform.InputConstants;
import mt.mixin.MultiLineEditBoxAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

class StyledTextArea extends AbstractWidget {
    private static final float VISIBLE_ALPHA = 0.6f;
    private static final int INNER_PADDING = 8;
    private static final Set<Integer> READ_ONLY_KEYS = Set.of(InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT,
            InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_HOME, InputConstants.KEY_END,
            InputConstants.KEY_PAGEUP, InputConstants.KEY_PAGEDOWN);

    private final MultiLineEditBox box;
    private final List<FormattedCharSequence> placeholder;
    private boolean editable = true;

    StyledTextArea(int width, int height, Component placeholder, Component name) {
        super(0, 0, width, height, name);
        Font font = Minecraft.getInstance().font;
        this.box = MultiLineEditBox.builder().setShowBackground(false).setShowDecorations(false).build(font, width, height, name);
        this.placeholder = font.split(placeholder, width - INNER_PADDING);
    }

    private boolean hasText() {
        return !getValue().isEmpty() || isFocused();
    }

    void setEditable(boolean editable) {
        this.editable = editable;
    }

    void setCharacterLimit(int limit) {
        box.setCharacterLimit(limit);
    }

    void setValue(String value) {
        box.setValue(value);
    }

    String getValue() {
        return box.getValue();
    }

    void setValueListener(Consumer<String> listener) {
        box.setValueListener(listener);
    }

    @Override
    public void setX(int x) {
        super.setX(x);
        box.setX(x);
    }

    @Override
    public void setY(int y) {
        super.setY(y);
        box.setY(y);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        box.setFocused(focused);
    }

    @Override
    public boolean mouseClicked(@NotNull MouseButtonEvent event, boolean doubleClick) {
        return box.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(@NotNull MouseButtonEvent event, double dragX, double dragY) {
        return box.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(@NotNull MouseButtonEvent event) {
        return box.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return box.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(@NotNull CharacterEvent event) {
        return editable && box.charTyped(event);
    }

    @Override
    public boolean preeditUpdated(@Nullable PreeditEvent event) {
        return editable && box.preeditUpdated(event);
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (editable || event.isCopy() || event.isSelectAll() || READ_ONLY_KEYS.contains(event.key())) {
            return box.keyPressed(event);
        }
        return false;
    }

    @Override
    protected void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (!isFocused()) releaseSelection();
        ConfigStyle.panel(graphics, ConfigStyle.field(editable && (isFocused() || isHovered())),
                getX(), getY(), getWidth(), getHeight(), ConfigStyle.textAlpha(editable, alpha));
        if (alpha < VISIBLE_ALPHA && hasText()) return;
        if (hasText()) {
            box.extractRenderState(graphics, mouseX, mouseY, partialTick);
            return;
        }
        Font font = Minecraft.getInstance().font;
        int top = getY() + (getHeight() - placeholder.size() * font.lineHeight) / 2 + 1;
        for (int i = 0; i < placeholder.size(); i++) {
            FormattedCharSequence line = placeholder.get(i);
            ConfigStyle.text(graphics, font, line, getX() + (getWidth() - font.width(line)) / 2, top + i * font.lineHeight,
                    alpha * ConfigStyle.QUIET);
        }
    }

    private void releaseSelection() {
        MultilineTextField field = ((MultiLineEditBoxAccessor) box).midnightthoughts$getTextField();
        if (!field.hasSelection()) return;
        field.setSelecting(false);
        field.seekCursor(Whence.ABSOLUTE, field.cursor());
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        box.updateWidgetNarration(output);
    }
}
