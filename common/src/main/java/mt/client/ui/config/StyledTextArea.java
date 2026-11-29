package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.List;

class StyledTextArea extends MultiLineEditBox {
    private static final float VISIBLE_ALPHA = 0.6f;

    private final List<FormattedCharSequence> placeholder;

    StyledTextArea(int width, int height, Component placeholder, Component name) {
        super(Minecraft.getInstance().font, 0, 0, width, height, Component.empty(), name);
        this.placeholder = Minecraft.getInstance().font.split(placeholder, width - totalInnerPadding());
    }

    private boolean hasText() {
        return !getValue().isEmpty() || isFocused();
    }

    @Override
    public void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (alpha < VISIBLE_ALPHA && hasText()) {
            renderBackground(graphics);
            return;
        }
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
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
            ConfigStyle.text(graphics, font, line, getX() + (getWidth() - font.width(line)) / 2, top + i * font.lineHeight,
                    alpha * ConfigStyle.QUIET);
        }
    }

    @Override
    protected void renderDecorations(@NotNull GuiGraphics graphics) {
    }

    @Override
    protected void renderBackground(@NotNull GuiGraphics graphics) {
        ConfigStyle.panel(graphics, isFocused() ? ConfigStyle.FIELD_HOVER : ConfigStyle.FIELD,
                getX(), getY(), getWidth(), getHeight(), alpha);
    }
}
