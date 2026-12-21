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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

class CycleSelector<T> extends AbstractButton {
    private final Component name;
    private final List<T> values;
    private final Function<T, Component> label;
    private final Consumer<T> setter;
    private final Runnable changed;
    private int index;
    private boolean flat;
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();

    CycleSelector(int width, int height, Component name, List<T> values, T current,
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

    void setFlat() {
        flat = true;
    }

    @Override
    public void onPress(@NotNull InputWithModifiers input) {
        index = (index + 1) % values.size();
        T value = values.get(index);
        setter.accept(value);
        setMessage(label.apply(value));
        changed.run();
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (flat) {
            if (ConfigStyle.highlighted(this) && active) {
                graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), ConfigStyle.argb(ConfigStyle.TEXT, alpha * 0.08f));
            }
            Font font = Minecraft.getInstance().font;
            ConfigStyle.text(graphics, font, fit.update(font, getMessage(), getWidth() - 8).text(), getX() + 4, getY() + (getHeight() - font.lineHeight) / 2 + 1,
                    ConfigStyle.TEXT, ConfigStyle.textAlpha(active, alpha));
            return;
        }
        ConfigStyle.button(graphics, getX(), getY(), getWidth(), getHeight(), ConfigStyle.highlighted(this), active, alpha);
        ConfigStyle.centered(graphics, Minecraft.getInstance().font, fit, getMessage(), getX(), getY(), getWidth(), getHeight(),
                ConfigStyle.textAlpha(active, alpha));
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(name, getMessage()));
    }
}
