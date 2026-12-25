package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class PageKit {
    static final int OPTION_HEIGHT = 40;
    static final int CONTROL_WIDTH = 120;
    static final int ROW = 23;
    static final int GAP = 4;
    static final int TRAILING_SIZE = 16;
    static final int SECTION_HEIGHT = 28;
    static final int FIRST_SECTION_HEIGHT = 22;

    private static final int DESCRIPTION_LINES = 2;
    private static final int LABEL_GAP = 12;
    private static final float DIVIDER_ALPHA = 0.1f;
    private static final int TRAILING_GAP = 6;
    private static final int MIN_COLUMN = 60;
    private static final int SECTION_LINE = 2;
    private static final int SECTION_TEXT_GAP = 8;
    private static final float SECTION_LINE_ALPHA = 0.25f;
    private static final float TABLE_ROW = 0.30f;
    private static final float TABLE_STRIPE = 0.38f;

    private PageKit() {}

    static void option(ScrollPage.Block block, int width, Component name, Component description, boolean divider,
            AbstractWidget... controls) {
        int controlsWidth = -GAP;
        for (AbstractWidget control : controls) controlsWidth += control.getWidth() + GAP;
        int labelWidth = controlsWidth;
        Label label = new Label(name, description);
        block.paint(0, (graphics, x, top, w, alpha, mouseX, mouseY) -> {
            label.render(graphics, x, top, w - labelWidth - LABEL_GAP, true, alpha, mouseX, mouseY);
            if (divider) divider(graphics, x, w, top + OPTION_HEIGHT - 3, alpha);
        });
        int x = width - controlsWidth;
        for (AbstractWidget control : controls) {
            block.add(control, x, controlY(control));
            x += control.getWidth() + GAP;
        }
    }

    static int controlY(AbstractWidget control) {
        return (OPTION_HEIGHT - 4 - control.getHeight()) / 2;
    }

    static int labelWidth(int width, AbstractWidget control) {
        return width - control.getWidth() - LABEL_GAP;
    }

    static void divider(GuiGraphics graphics, int left, int width, int y, float alpha) {
        graphics.fill(left, y, left + width, y + 1, ConfigStyle.argb(ConfigStyle.TEXT, alpha * DIVIDER_ALPHA));
    }

    static void section(ScrollPage.Block block, Component title) {
        Font font = Minecraft.getInstance().font;
        String text = title.getString().toUpperCase(Locale.ROOT);
        int textWidth = font.width(text);
        block.paint(block.height() - SECTION_HEIGHT, (graphics, x, top, w, alpha, mouseX, mouseY) -> {
            int center = x + w / 2;
            int lineY = top + SECTION_HEIGHT / 2 - SECTION_LINE / 2;
            int line = ConfigStyle.argb(ConfigStyle.TEXT, alpha * SECTION_LINE_ALPHA);
            graphics.fill(x, lineY, center - textWidth / 2 - SECTION_TEXT_GAP, lineY + SECTION_LINE, line);
            graphics.fill(center + (textWidth - 1) / 2 + SECTION_TEXT_GAP, lineY, x + w, lineY + SECTION_LINE, line);
            ConfigStyle.text(graphics, font, text, center - textWidth / 2, top + (SECTION_HEIGHT - font.lineHeight) / 2 + 1,
                    ConfigStyle.TEXT, alpha);
        });
    }

    record Table(int x, int[] widths) {
        int width() {
            int total = -GAP;
            for (int column : widths) total += column + GAP;
            return total;
        }
    }

    static Table table(int pageWidth, int[] widths, boolean trailing) {
        int[] columns = widths.clone();
        int extra = trailing ? TRAILING_GAP + TRAILING_SIZE : 0;
        int overflow = new Table(0, columns).width() + extra - pageWidth;
        if (overflow > 0) columns[0] = Math.max(MIN_COLUMN, columns[0] - overflow);
        int total = new Table(0, columns).width() + extra;
        return new Table(Math.max(0, (pageWidth - total) / 2), columns);
    }

    static void tableRow(ScrollPage.Block block, int y, Table table, boolean head, boolean stripe) {
        int width = table.width();
        block.paint(y, (graphics, origin, top, w, alpha, mouseX, mouseY) -> {
            int x = origin + table.x();
            if (!head) {
                graphics.fill(x, top, x + width, top + ROW, ConfigStyle.argb(0x000000, alpha * (stripe ? TABLE_STRIPE : TABLE_ROW)));
                if (mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + ROW) {
                    graphics.fill(x, top, x + width, top + ROW, ConfigStyle.argb(ConfigStyle.TEXT, alpha * 0.04f));
                }
            }
            graphics.fill(x, top + ROW - 1, x + width, top + ROW,
                    ConfigStyle.argb(ConfigStyle.TEXT, alpha * (head ? 0.16f : 0.06f)));
        });
    }

    static int columns(ScrollPage.Block block, int y, Table table, AbstractWidget... widgets) {
        int x = table.x();
        for (int i = 0; i < widgets.length; i++) {
            if (widgets[i] != null) block.add(widgets[i], x, y + (ROW - 1 - widgets[i].getHeight()) / 2);
            x += table.widths()[i] + GAP;
        }
        return y + ROW;
    }

    static void trailing(ScrollPage.Block block, int y, Table table, AbstractWidget widget) {
        block.add(widget, table.x() + table.width() + TRAILING_GAP, y + (ROW - 1 - widget.getHeight()) / 2);
    }

    static int empty(ScrollPage.Block block, int y, Component text) {
        Font font = Minecraft.getInstance().font;
        String shown = text.getString();
        int width = font.width(shown);
        block.paint(y,
                (graphics, x, top, w, alpha, mouseX, mouseY) -> ConfigStyle.text(graphics, font, shown, RenderUtils.centeredX(x, w, width), top + 8, ConfigStyle.TEXT,
                        alpha * ConfigStyle.QUIET));
        return y + ROW;
    }

    static StyledLabel head(int width, Component text) {
        return new StyledLabel(width, text, ConfigStyle.QUIET);
    }

    static final class Label {
        private final Component name;
        private final Component description;
        private final ConfigStyle.Fit title = new ConfigStyle.Fit();
        private List<String> lines = List.of();
        private int linesWidth = -1;
        private boolean cut;

        Label(Component name, Component description) {
            this.name = name;
            this.description = description;
        }

        void render(GuiGraphics graphics, int left, int top, int width, boolean active, float alpha, int mouseX, int mouseY) {
            Font font = Minecraft.getInstance().font;
            title.update(font, name, width);
            ConfigStyle.text(graphics, font, title.text(), left, top + 4, ConfigStyle.TEXT, ConfigStyle.textAlpha(active, alpha));
            if (linesWidth != width) {
                List<String> split = new ArrayList<>();
                for (FormattedText part : font.getSplitter().splitLines(description, Math.max(1, width), Style.EMPTY)) {
                    split.add(part.getString());
                }
                cut = split.size() > DESCRIPTION_LINES || title.cut();
                if (split.size() > DESCRIPTION_LINES) {
                    String rest = String.join(" ", split.subList(DESCRIPTION_LINES - 1, split.size()));
                    split = new ArrayList<>(split.subList(0, DESCRIPTION_LINES - 1));
                    split.add(RenderUtils.truncateWithEllipsis(font, rest, width));
                }
                lines = split;
                linesWidth = width;
            }
            for (int i = 0; i < lines.size(); i++) {
                ConfigStyle.text(graphics, font, lines.get(i), left, top + 15 + i * font.lineHeight,
                        ConfigStyle.TEXT, alpha * ConfigStyle.QUIET);
            }
            if (cut && alpha > 0.5f && mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < top + OPTION_HEIGHT - 4) {
                ConfigStyle.requestTooltip(name, description);
            }
        }
    }
}
