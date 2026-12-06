package mt.client.ui.config;

import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

final class IdSuggestionMenu {
    private static final int ROW_HEIGHT = 22;
    private static final int PADDING = 6;
    private static final int ROWS = 6;
    private static final int Z = 400;

    private int left;
    private int right;
    private int bottom;
    private Shown shown;

    void resize(int left, int right, int bottom) {
        this.left = left;
        this.right = right;
        this.bottom = bottom;
        shown = null;
    }

    void render(GuiGraphics graphics, IdField field, int mouseX, int mouseY) {
        Shown menu = menu(field);
        if (menu == null) return;
        Font font = Minecraft.getInstance().font;
        int total = menu.found().size();
        int rows = Math.min(total, ROWS);
        int first = field.scroll(total, rows);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Z);
        ConfigStyle.panel(graphics, ConfigStyle.MODAL, menu.x(), menu.y(), menu.width(), menu.height(), 1.0f);
        int rowRight = menu.x() + menu.width() - (total > rows ? 6 : 2);
        for (int row = 0; row < rows; row++) {
            int i = first + row;
            int top = menu.y() + 2 + row * ROW_HEIGHT;
            boolean over = mouseX >= menu.x() && mouseX < menu.x() + menu.width() && mouseY >= top && mouseY < top + ROW_HEIGHT;
            if (over) {
                graphics.fill(menu.x() + 2, top, rowRight, top + ROW_HEIGHT,
                        ConfigStyle.argb(ConfigStyle.TEXT, 0.12f));
            }
            ConfigStyle.text(graphics, font, menu.names().get(i), menu.x() + PADDING, top + 2, ConfigStyle.TEXT, 1.0f);
            ConfigStyle.text(graphics, font, menu.ids().get(i), menu.x() + PADDING, top + 2 + font.lineHeight + 1,
                    ConfigStyle.TEXT_ACCENT, 0.8f);
        }
        if (total > rows) {
            int track = menu.height() - 4;
            int thumb = Math.max(8, track * rows / total);
            int thumbY = menu.y() + 2 + (track - thumb) * first / (total - rows);
            graphics.fill(menu.x() + menu.width() - 4, thumbY, menu.x() + menu.width() - 2, thumbY + thumb,
                    ConfigStyle.argb(ConfigStyle.TEXT, 0.5f));
        }
        graphics.pose().popPose();
    }

    boolean click(IdField field, double mouseX, double mouseY) {
        Shown menu = menu(field);
        if (menu == null) return false;
        int top = menu.y() + 2;
        int total = menu.found().size();
        int rows = Math.min(total, ROWS);
        if (mouseX < menu.x() || mouseX >= menu.x() + menu.width() || mouseY < top || mouseY >= top + rows * ROW_HEIGHT) {
            return false;
        }
        field.accept(menu.found().get(field.scroll(total, rows) + (int) ((mouseY - top) / ROW_HEIGHT)));
        return true;
    }

    boolean scroll(IdField field, double mouseX, double mouseY, double delta) {
        if (!covers(field, mouseX, mouseY)) return false;
        field.scrollBy(-(int) Math.signum(delta));
        return true;
    }

    boolean covers(IdField field, double mouseX, double mouseY) {
        Shown menu = menu(field);
        return menu != null && mouseX >= menu.x() && mouseX < menu.x() + menu.width()
                && mouseY >= menu.y() && mouseY < menu.y() + menu.height();
    }

    private Shown menu(IdField field) {
        if (field == null) return null;
        List<String> found = field.suggestions();
        if (found.isEmpty()) return null;
        if (shown == null || shown.field() != field || shown.found() != found
                || shown.fieldX() != field.getX() || shown.fieldY() != field.getY()) {
            shown = build(field, found);
        }
        return shown;
    }

    private Shown build(IdField field, List<String> found) {
        Font font = Minecraft.getInstance().font;
        int width = field.getWidth();
        for (String id : found) {
            width = Math.max(width, Math.max(font.width(field.name(id)), font.width(id)) + PADDING * 2);
        }
        width = Math.min(width, right - left);
        int textWidth = width - PADDING * 2;
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (String id : found) {
            names.add(RenderUtils.truncateWithEllipsis(font, field.name(id), textWidth));
            ids.add(RenderUtils.truncateWithEllipsis(font, id, textWidth));
        }
        int height = Math.min(found.size(), ROWS) * ROW_HEIGHT + 4;
        int x = Math.max(left, Math.min(field.getX(), right - width));
        int below = field.getY() + field.getHeight() + 2;
        int y = below + height <= bottom ? below : field.getY() - 2 - height;
        return new Shown(field, found, field.getX(), field.getY(), x, y, width, height, names, ids);
    }

    private record Shown(IdField field, List<String> found, int fieldX, int fieldY, int x, int y, int width, int height,
                         List<String> names, List<String> ids) {}
}
