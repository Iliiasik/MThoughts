package mt.client.ui.config;

import com.mojang.blaze3d.platform.InputConstants;
import mt.client.ui.engine.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

class ValueSlider extends AbstractSliderButton {
    private static final int VALUE_PADDING = 10;
    private static final int VALUE_MIN_WIDTH = 40;
    private static final int VALUE_GAP = 4;
    private static final int HANDLE_INSET = 2;
    private static final float VALUE_SHADE = 0.3f;

    private final Component name;
    private final int min;
    private final int max;
    private final IntFunction<Component> label;
    private final IntConsumer setter;
    private final Runnable changed;
    private final int valueWidth;
    private int current;
    private boolean held;
    private final ConfigStyle.Fit fit = new ConfigStyle.Fit();

    ValueSlider(int trackWidth, int height, Component name, int min, int max, int current,
            IntFunction<Component> label, IntConsumer setter, Runnable changed) {
        super(0, 0, trackWidth + valueWidth(label, min, max) + VALUE_GAP, height, Component.empty(),
                fraction(Mth.clamp(current, min, max), min, max));
        this.name = name;
        this.min = min;
        this.max = max;
        this.label = label;
        this.setter = setter;
        this.changed = changed;
        this.valueWidth = valueWidth(label, min, max);
        this.current = Mth.clamp(current, min, max);
        updateMessage();
    }

    private static int valueWidth(IntFunction<Component> label, int min, int max) {
        Font font = Minecraft.getInstance().font;
        int widest = Math.max(font.width(label.apply(min)), font.width(label.apply(max)));
        return Math.max(VALUE_MIN_WIDTH, widest + VALUE_PADDING);
    }

    private static double fraction(int value, int min, int max) {
        return max == min ? 0.0 : (value - min) / (double) (max - min);
    }

    private int trackX() {
        return getX() + valueWidth + VALUE_GAP;
    }

    private int trackWidth() {
        return getWidth() - valueWidth - VALUE_GAP;
    }

    private int travel() {
        return trackWidth() - HANDLE_INSET * 2 - ConfigStyle.SLIDER_WIDTH;
    }

    @Override
    protected void updateMessage() {
        setMessage(label.apply(current));
    }

    @Override
    protected void applyValue() {
        int next = min + (int) Math.round(value * (max - min));
        if (next == current) return;
        current = next;
        setter.accept(current);
        changed.run();
    }

    private void moveTo(double mouseX) {
        double next = (mouseX - (trackX() + HANDLE_INSET + ConfigStyle.SLIDER_WIDTH / 2.0)) / travel();
        value = Mth.clamp(next, 0.0, 1.0);
        applyValue();
        updateMessage();
    }

    private void step(int delta) {
        int next = Mth.clamp(current + delta, min, max);
        value = fraction(next, min, max);
        applyValue();
        updateMessage();
    }

    @Override
    public void onClick(@NotNull MouseButtonEvent event, boolean doubleClick) {
        held = true;
        if (event.x() >= trackX()) moveTo(event.x());
    }

    @Override
    protected void onDrag(@NotNull MouseButtonEvent event, double dragX, double dragY) {
        held = true;
        moveTo(event.x());
    }

    void release() {
        held = false;
    }

    @Override
    public boolean keyPressed(@NotNull KeyEvent event) {
        if (event.key() == InputConstants.KEY_LEFT) {
            step(-1);
            return true;
        }
        if (event.key() == InputConstants.KEY_RIGHT) {
            step(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractWidgetRenderState(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        float shown = ConfigStyle.textAlpha(active, alpha);
        graphics.fill(getX(), getY(), getX() + valueWidth, getY() + getHeight(),
                ConfigStyle.argb(0x000000, VALUE_SHADE * alpha));
        ConfigStyle.centered(graphics, Minecraft.getInstance().font, fit, getMessage(), getX(), getY(), valueWidth, getHeight(),
                shown);

        int trackX = trackX();
        int trackWidth = trackWidth();
        ConfigStyle.panel(graphics, ConfigStyle.SLIDE_AREA, trackX, getY(), trackWidth, getHeight(), shown);
        int handleX = trackX + HANDLE_INSET + (int) Math.round(fraction(current, min, max) * travel());
        RenderHelper.blitNineSlice(graphics,
                (ConfigStyle.highlighted(this) || held) && active ? ConfigStyle.SLIDER_HOVER : ConfigStyle.SLIDER,
                handleX, getY() + HANDLE_INSET, ConfigStyle.SLIDER_WIDTH, getHeight() - HANDLE_INSET * 2,
                ConfigStyle.SLIDER_WIDTH, ConfigStyle.SLIDER_WIDTH, 1, 1, shown);
    }

    @Override
    public void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, CommonComponents.optionNameValue(name, getMessage()));
    }
}
