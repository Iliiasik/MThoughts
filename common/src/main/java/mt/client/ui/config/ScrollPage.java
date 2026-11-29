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
import java.util.function.DoubleSupplier;

final class ScrollPage extends AbstractContainerEventHandler implements Pane {
    private static final int SCROLLBAR_WIDTH = 8;
    private static final int SCROLLBAR_GAP = 8;
    static final int GUTTER = SCROLLBAR_WIDTH + SCROLLBAR_GAP;
    private static final int SCROLLBAR_MIN = 32;
    private static final int SCROLL_STEP = 20;
    private static final DoubleSupplier ALWAYS = () -> 1.0;

    private final int left;
    private final int top;
    private final int right;
    private final int bottom;
    private final List<Block> blocks = new ArrayList<>();
    private int contentHeight;
    private double scroll;
    private float alpha = 1.0f;
    private boolean dragging;
    private DoubleSupplier visibility = ALWAYS;
    private Reveal scrollbar;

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

    private record Decoration(int y, int height, Painter painter) {}

    static final class Block {
        private final int height;
        private final DoubleSupplier space;
        private final DoubleSupplier opacity;
        private final List<Item> items = new ArrayList<>();
        private final List<Decoration> decorations = new ArrayList<>();
        private final boolean layer;
        private float offset;
        private float shown;
        private float alpha;

        private Block(int height, DoubleSupplier space, DoubleSupplier opacity, boolean layer) {
            this.height = height;
            this.space = space;
            this.opacity = opacity;
            this.layer = layer;
        }

        void add(AbstractWidget widget, int x, int y) {
            items.add(new Item(widget, x, y));
        }

        void paint(int y, int height, Painter painter) {
            decorations.add(new Decoration(y, height, painter));
        }
    }

    Block block(int height) {
        return add(new Block(height, ALWAYS, ALWAYS, false));
    }

    Block block(int height, Reveal reveal) {
        return block(height, reveal.space(), reveal.opacity());
    }

    Block block(int height, DoubleSupplier space, DoubleSupplier opacity) {
        return add(new Block(height, space, opacity, false));
    }

    Block fade(DoubleSupplier visibility) {
        return add(new Block(PageKit.OPTION_HEIGHT, ALWAYS, visibility, false));
    }

    Block layer(int height, DoubleSupplier visibility) {
        return add(new Block(height, ALWAYS, visibility, true));
    }

    private Block add(Block block) {
        blocks.add(block);
        return block;
    }

    int fullHeight() {
        int total = 0;
        for (Block block : blocks) total += block.height;
        return total;
    }

    int contentWidth() {
        return right - left - GUTTER;
    }

    void setVisibility(DoubleSupplier visibility) {
        this.visibility = visibility;
    }

    private boolean shown() {
        return visibility.getAsDouble() >= 0.5;
    }

    private void layout() {
        float offset = 0;
        float layerTop = 0;
        float layerBottom = 0;
        boolean inLayer = false;
        for (Block block : blocks) {
            block.shown = (float) Mth.clamp(block.space.getAsDouble(), 0.0, 1.0);
            block.alpha = (float) Mth.clamp(block.opacity.getAsDouble(), 0.0, 1.0);
            if (block.layer) {
                if (!inLayer) {
                    layerTop = offset;
                    layerBottom = offset;
                    inLayer = true;
                }
                block.offset = layerTop;
                layerBottom = Math.max(layerBottom, layerTop + block.height);
                continue;
            }
            if (inLayer) {
                offset = layerBottom;
                inLayer = false;
            }
            block.offset = offset;
            offset += block.height * block.shown;
        }
        contentHeight = Math.round(inLayer ? layerBottom : offset);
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
        if (button == 0) dragging = false;
    }

    @Override
    public double getScrollAmount() {
        return scroll;
    }

    @Override
    public void setScrollAmount(double amount) {
        layout();
        scroll = Mth.clamp(amount, 0, maxScroll());
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        setScrollAmount(scroll);
        if (scrollbar == null) scrollbar = new Reveal(() -> maxScroll() > 0);
        float pageAlpha = alpha * (float) visibility.getAsDouble();
        if (pageAlpha <= 0.01f) return;
        boolean inside = isMouseOver(mouseX, mouseY);
        int origin = top - (int) scroll;
        graphics.enableScissor(left, top, right, bottom);
        for (Block block : blocks) {
            if (block.alpha <= 0.01f) continue;
            int whole = (int) Math.floor(block.offset);
            int blockTop = origin + whole;
            if (blockTop + block.height < top || blockTop > bottom) continue;
            graphics.pose().pushPose();
            graphics.pose().translate(0, block.offset - whole, 0);
            float shown = pageAlpha * block.alpha;
            boolean live = inside && block.alpha >= 0.5f;
            int mx = live ? mouseX : -1;
            int my = live ? mouseY : -1;
            for (Decoration decoration : block.decorations) {
                decoration.painter.paint(graphics, left, blockTop + decoration.y, contentWidth(), shown, mx, my);
            }
            for (Item item : block.items) {
                AbstractWidget widget = item.widget;
                widget.setX(left + item.x);
                widget.setY(blockTop + item.y);
                if (widget.getY() + widget.getHeight() < top || widget.getY() > bottom) continue;
                widget.setAlpha(shown);
                widget.render(graphics, mx, my, partialTick);
            }
            graphics.pose().popPose();
        }
        graphics.disableScissor();
        float barAlpha = pageAlpha * (float) scrollbar.getAsDouble();
        if (barAlpha <= 0.01f) return;
        int max = maxScroll();
        int x = right - SCROLLBAR_WIDTH;
        int area = bottom - top;
        int thumb = Mth.clamp(area * area / Math.max(1, contentHeight), SCROLLBAR_MIN, area - 8);
        int thumbY = top + (max > 0 ? (int) (scroll * (area - thumb) / max) : 0);
        graphics.fill(x, top, x + SCROLLBAR_WIDTH, bottom, ConfigStyle.argb(ConfigStyle.SKY_DEEP, barAlpha));
        boolean over = mouseX >= x && mouseX < x + SCROLLBAR_WIDTH && mouseY >= thumbY && mouseY < thumbY + thumb;
        RenderHelper.blitNineSlice(graphics, over || dragging ? ConfigStyle.PAGE_SLIDER_HOVER : ConfigStyle.PAGE_SLIDER,
                x, thumbY, SCROLLBAR_WIDTH, thumb, SCROLLBAR_WIDTH, SCROLLBAR_WIDTH, 1, 1, barAlpha);
    }

    @Override
    public @NotNull List<? extends GuiEventListener> children() {
        if (!shown()) return List.of();
        List<GuiEventListener> visible = new ArrayList<>();
        for (Block block : blocks) {
            if (block.alpha < 0.5f) continue;
            for (Item item : block.items) {
                AbstractWidget widget = item.widget;
                if (widget.getY() + widget.getHeight() > top && widget.getY() < bottom) visible.add(widget);
            }
        }
        return visible;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return shown() && mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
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
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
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
