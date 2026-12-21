package mt.client.ui.config;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

class DeleteButton extends Button {
    DeleteButton(int width, int height, Component name, OnPress onPress) {
        super(0, 0, width, height, name, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = ConfigStyle.highlighted(this) && active;
        ConfigStyle.button(graphics, getX(), getY(), getWidth(), getHeight(), highlighted, active, alpha);
        float icon = ConfigStyle.pixelWidth(ConfigStyle.DELETE_SIZE, 1.0f);
        ConfigStyle.pixelArt(graphics, highlighted ? ConfigStyle.DELETE_HOVER : ConfigStyle.DELETE,
                getX() + (getWidth() - icon) / 2.0f, getY() + (getHeight() - icon) / 2.0f,
                ConfigStyle.DELETE_SIZE, ConfigStyle.DELETE_SIZE, 1.0f, ConfigStyle.textAlpha(active, alpha));
    }
}
