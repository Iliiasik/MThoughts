package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

class StyledButton extends Button {
    static final int TEXT_PADDING = 8;

    private boolean selected;
    private boolean control;
    private boolean left;
    private boolean right;
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();

    StyledButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    void alignLeft() {
        left = true;
    }

    void alignRight() {
        right = true;
    }

    StyledButton control() {
        control = true;
        return this;
    }

    void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = selected || ConfigStyle.highlighted(this);
        if (control) {
            ConfigStyle.panel(graphics, highlighted && active ? ConfigStyle.CONTROL_HOVER : ConfigStyle.CONTROL,
                    getX(), getY(), getWidth(), getHeight(), ConfigStyle.textAlpha(active, alpha));
        } else {
            ConfigStyle.button(graphics, getX(), getY(), getWidth(), getHeight(), highlighted, active, alpha);
        }
        Font font = Minecraft.getInstance().font;
        int room = left || right ? getWidth() - TEXT_PADDING * 2 : getWidth() - 8;
        fit.update(font, getMessage(), room);
        if (isHovered && fit.cut()) ConfigStyle.requestTooltip(getMessage());
        if (left || right) {
            int textX = left ? getX() + TEXT_PADDING : getX() + getWidth() - TEXT_PADDING - fit.width();
            ConfigStyle.text(graphics, font, fit.text(), textX, getY() + (getHeight() - font.lineHeight) / 2 + 1,
                    ConfigStyle.TEXT, ConfigStyle.textAlpha(active, alpha));
            return;
        }
        ConfigStyle.centered(graphics, font, fit, getMessage(), getX(), getY(), getWidth(), getHeight(),
                ConfigStyle.textAlpha(active, alpha));
    }
}
