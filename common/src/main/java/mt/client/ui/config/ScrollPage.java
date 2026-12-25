package mt.client.ui.config;

import mt.client.ui.engine.RenderHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

final class ScrollPage extends AbstractContainerEventHandler implements Pane {
    private static final int SCROLLBAR_WIDTH = 8;
    private static final int SCROLLBAR_GAP = 8;
    static final int GUTTER = SCROLLBAR_WIDTH + SCROLLBAR_GAP;
    private static final int SCROLLBAR_MIN = 32;
    private static final int SCROLL_STEP = 20;
    private static final BooleanSupplier ENABLED = () -> true;

    private final int left;
    private final int top;
    private final int right;
    private final int bottom;
    private final List<Block> blocks = new ArrayList<>();
    private int contentHeight;
    private double scroll;
    private float alpha = 1.0f;
    private boolean dragging;

    ScrollPage(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    interface Painter {
        void paint(GuiGraphics graphics, int x, int y, int width, float alpha, int mouseX, int mouseY);
    }

    private record Item(AbstractWidget widget, int x, int y) {}

    private record Decoration(int y, Painter painter) {}

    static final class Block {
        private final int height;
        private final BooleanSupplier enabled;
        private final Reveal lit;
        private final List<Item> items = new ArrayList<>();
        private final List<Decoration> decorations = new ArrayList<>();
        private int offset;
        private float alpha;

        private Block(int height, BooleanSupplier enabled) {
            this.height = height;
            this.enabled = enabled;
            this.lit = new Reveal(enabled, ConfigStyle.DIM_MS);
        }

        int height() {
            return height;
        }

        void add(AbstractWidget widget, int x, int y) {
            items.add(new Item(widget, x, y));
        }

        void paint(int y, Painter painter) {
            decorations.add(new Decoration(y, painter));
        }
    }

    Block block(int height) {
        return block(height, ENABLED);
    }

    Block block(int height, BooleanSupplier enabled) {
        Block block = new Block(height, enabled);
        blocks.add(block);
        return block;
    }

    boolean isEmpty() {
        return blocks.isEmpty();
    }

    int contentWidth() {
        return right - left - GUTTER;
    }

    private void layout() {
        int offset = 0;
        for (Block block : blocks) {
            block.alpha = ConfigStyle.DISABLED + (1.0f - ConfigStyle.DISABLED) * (float) block.lit.getAsDouble();
            block.offset = offset;
            offset += block.height;
        }
        contentHeight = offset;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight - (bottom - top));
    }

    @Override
    public void setAlpha(float alpha) {
        this.alpha = alpha;
    }

    @Override
    public void release(int button) {
        if (button != 0) return;
        dragging = false;
        for (Block block : blocks) {
            for (Item item : block.items) {
                if (item.widget instanceof ValueSlider slider) slider.release();
            }
        }
    }

    @Override
    public double getScrollAmount() {
        return scroll;
    }

    @Override
    public void setScrollAmount(double amount) {
        layout();
        scroll = Mth.clamp(amount, 0, maxScroll());
        int origin = top - (int) scroll;
        for (Block block : blocks) {
            for (Item item : block.items) {
                item.widget.setX(left + item.x);
                item.widget.setY(origin + block.offset + item.y);
            }
        }
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        setScrollAmount(scroll);
        if (alpha <= 0.01f) return;
        boolean inside = isMouseOver(mouseX, mouseY);
        int origin = top - (int) scroll;
        graphics.enableScissor(left, top, right, bottom);
        for (Block block : blocks) {
            int blockTop = origin + block.offset;
            if (blockTop + block.height < top || blockTop > bottom) continue;
            float shown = alpha * block.alpha;
            boolean live = inside && block.enabled.getAsBoolean();
            int mx = live ? mouseX : -1;
            int my = live ? mouseY : -1;
            for (Decoration decoration : block.decorations) {
                decoration.painter.paint(graphics, left, blockTop + decoration.y, contentWidth(), shown,
                        inside ? mouseX : -1, inside ? mouseY : -1);
            }
            for (Item item : block.items) {
                AbstractWidget widget = item.widget;
                if (widget.getY() + widget.getHeight() < top || widget.getY() > bottom) continue;
                widget.setAlpha(shown);
                widget.render(graphics, mx, my, partialTick);
            }
        }
        graphics.disableScissor();
        int max = maxScroll();
        if (max <= 0) return;
        int x = right - SCROLLBAR_WIDTH;
        int area = bottom - top;
        int thumb = Mth.clamp(area * area / Math.max(1, contentHeight), SCROLLBAR_MIN, area - 8);
        int thumbY = top + (int) (scroll * (area - thumb) / max);
        graphics.fill(x, top, x + SCROLLBAR_WIDTH, bottom, ConfigStyle.argb(ConfigStyle.SKY_DEEP, alpha));
        boolean over = mouseX >= x && mouseX < x + SCROLLBAR_WIDTH && mouseY >= thumbY && mouseY < thumbY + thumb;
        RenderHelper.blitNineSlice(graphics, over || dragging ? ConfigStyle.PAGE_SLIDER_HOVER : ConfigStyle.PAGE_SLIDER,
                x, thumbY, SCROLLBAR_WIDTH, thumb, SCROLLBAR_WIDTH, SCROLLBAR_WIDTH, 1, 1, alpha);
    }

    @Override
    public @NotNull List<? extends GuiEventListener> children() {
        List<GuiEventListener> visible = new ArrayList<>();
        for (Block block : blocks) {
            if (!block.enabled.getAsBoolean()) continue;
            for (Item item : block.items) {
                AbstractWidget widget = item.widget;
                if (widget.getY() + widget.getHeight() > top && widget.getY() < bottom) visible.add(widget);
            }
        }
        return visible;
    }

    boolean shows(AbstractWidget widget) {
        return children().contains(widget);
    }

    int popupRoom(int anchorTop, int anchorBottom) {
        return Math.max(bottom - anchorBottom, anchorTop - top);
    }

    int popupTop(int anchorTop, int anchorBottom, int height) {
        return anchorBottom + height <= bottom || bottom - anchorBottom >= anchorTop - top ? anchorBottom : anchorTop - height;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) return false;
        if (button == 0 && maxScroll() > 0 && mouseX >= right - SCROLLBAR_WIDTH) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            int area = bottom - top;
            int thumb = Mth.clamp(area * area / Math.max(1, contentHeight), SCROLLBAR_MIN, area - 8);
            setScrollAmount(scroll + dragY * maxScroll() / Math.max(1, area - thumb));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double delta) {
        if (!isMouseOver(mouseX, mouseY)) return false;
        setScrollAmount(scroll - delta * SCROLL_STEP);
        return true;
    }

    @Override
    public @NotNull NarrationPriority narrationPriority() {
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(@NotNull NarrationElementOutput output) {
    }
}
