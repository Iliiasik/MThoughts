package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

class ToggleButton extends AbstractButton {
    private static final float SLIDE_MS = 180.0f;

    private final Component name;
    private final Consumer<Boolean> setter;
    private final Runnable changed;
    private boolean value;
    private final Reveal slide;
    private final ConfigStyle.Fit leftFit = new ConfigStyle.Fit();
    private final ConfigStyle.Fit rightFit = new ConfigStyle.Fit();

    ToggleButton(int width, int height, Component name, boolean value, Consumer<Boolean> setter, Runnable changed) {
        super(0, 0, width, height, label(value));
        this.name = name;
        this.value = value;
        this.setter = setter;
        this.changed = changed;
        this.slide = new Reveal(() -> this.value, SLIDE_MS);
    }

    private static Component label(boolean value) {
        return value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
    }

    @Override
    public void onPress(@NotNull InputWithModifiers input) {
        value = !value;
        setter.accept(value);
        setMessage(label(value));
        changed.run();
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int half = getWidth() / 2;
        float panelAlpha = ConfigStyle.textAlpha(active, alpha);
        int knob = getX() + Math.round((float) slide.getAsDouble() * (getWidth() - half));
        if (panelAlpha < 1.0f) {
            graphics.enableScissor(getX(), getY(), knob, getY() + getHeight());
            ConfigStyle.panel(graphics, ConfigStyle.FIELD, getX(), getY(), getWidth(), getHeight(), panelAlpha);
            graphics.disableScissor();
            graphics.enableScissor(knob + half, getY(), getX() + getWidth(), getY() + getHeight());
            ConfigStyle.panel(graphics, ConfigStyle.FIELD, getX(), getY(), getWidth(), getHeight(), panelAlpha);
            graphics.disableScissor();
        } else {
            ConfigStyle.panel(graphics, ConfigStyle.FIELD, getX(), getY(), getWidth(), getHeight(), panelAlpha);
        }
        ConfigStyle.panel(graphics, ConfigStyle.highlighted(this) && active ? ConfigStyle.FIELD_HOVER : ConfigStyle.FIELD_ACTIVE,
                knob, getY(), half, getHeight(), panelAlpha);
        ConfigStyle.centered(graphics, font, leftFit, CommonComponents.OPTION_OFF, getX(), getY(), half, getHeight(),
                ConfigStyle.textAlpha(active, value ? alpha * ConfigStyle.QUIET : alpha));
        ConfigStyle.centered(graphics, font, rightFit, CommonComponents.OPTION_ON, getX() + half, getY(), getWidth() - half, getHeight(),
                ConfigStyle.textAlpha(active, value ? alpha : alpha * ConfigStyle.QUIET));
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(name, getMessage()));
    }
}
