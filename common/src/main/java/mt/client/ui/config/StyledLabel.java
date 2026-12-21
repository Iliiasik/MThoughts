package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

class StyledLabel extends AbstractWidget {
    private static final int PADDING = 4;

    private final float strength;
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();

    StyledLabel(int width, Component text, float strength) {
        super(0, 0, width, ConfigStyle.FIELD_HEIGHT, text);
        this.strength = strength;
        active = false;
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        fit.update(font, getMessage(), getWidth() - PADDING * 2);
        if (isHovered && fit.cut()) ConfigStyle.requestTooltip(getMessage());
        ConfigStyle.text(graphics, font, fit.text(), getX() + PADDING, getY() + (getHeight() - font.lineHeight) / 2 + 1,
                ConfigStyle.TEXT, alpha * strength);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
