package mt.client.ui.config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

class SegmentSwitch extends AbstractButton {
    private static final long SLIDE_MS = 180;

    private final Component left;
    private final Component right;
    private final Consumer<Boolean> setter;
    private boolean value;
    private long changedAt;
    private float from;
    private final ConfigStyle.Fit leftFit = new ConfigStyle.Fit();
    private final ConfigStyle.Fit rightFit = new ConfigStyle.Fit();

    SegmentSwitch(int width, int height, Component left, Component right, boolean value, Consumer<Boolean> setter) {
        super(0, 0, width, height, value ? right : left);
        this.left = left;
        this.right = right;
        this.value = value;
        this.setter = setter;
        this.from = value ? 1.0f : 0.0f;
    }

    @Override
    public void onPress() {
        from = position();
        changedAt = System.currentTimeMillis();
        value = !value;
        setMessage(value ? right : left);
        setter.accept(value);
    }

    private float position() {
        float target = value ? 1.0f : 0.0f;
        float t = Math.min(1.0f, (System.currentTimeMillis() - changedAt) / (float) SLIDE_MS);
        return from + (target - from) * Reveal.easeInOut(t);
    }

    @Override
    protected void renderWidget(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int half = getWidth() / 2;
        ConfigStyle.panel(graphics, ConfigStyle.FIELD, getX(), getY(), getWidth(), getHeight(), alpha);
        graphics.pose().pushPose();
        graphics.pose().translate(position() * (getWidth() - half), 0, 0);
        ConfigStyle.panel(graphics, ConfigStyle.highlighted(this) ? ConfigStyle.FIELD_HOVER : ConfigStyle.FIELD_ACTIVE,
                getX(), getY(), half, getHeight(), alpha);
        graphics.pose().popPose();
        ConfigStyle.centered(graphics, font, leftFit, left, getX(), getY(), half, getHeight(),
                value ? alpha * ConfigStyle.QUIET : alpha);
        ConfigStyle.centered(graphics, font, rightFit, right, getX() + half, getY(), getWidth() - half, getHeight(),
                value ? alpha : alpha * ConfigStyle.QUIET);
    }

    @Override
    protected void updateWidgetNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
