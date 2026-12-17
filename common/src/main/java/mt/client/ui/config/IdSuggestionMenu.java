package mt.client.ui.config;

import com.mojang.blaze3d.platform.InputConstants;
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
    private static final int GAP = 2;
    private static final int INSET = 2;

    private int left;
    private int right;
    private Shown shown;

    record Target(IdField field, ScrollPage page) {}

    void resize(int left, int right) {
        this.left = left;
        this.right = right;
        shown = null;
    }

    void render(GuiGraphics graphics, Target target, int mouseX, int mouseY) {
        Shown menu = menu(target);
        if (menu == null) return;
        IdField field = target.field();
        Font font = Minecraft.getInstance().font;
        int total = menu.found().size();
        int rows = menu.rows();
        int first = field.scroll(total, rows);
        int selected = field.selected();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, Z);
        ConfigStyle.panel(graphics, ConfigStyle.MODAL, menu.x(), menu.y(), menu.width(), menu.height(), 1.0f);
        int rowRight = menu.x() + menu.width() - (total > rows ? 6 : 2);
        for (int row = 0; row < rows; row++) {
            int i = first + row;
            int top = menu.y() + INSET + row * ROW_HEIGHT;
            boolean over = mouseX >= menu.x() && mouseX < menu.x() + menu.width() && mouseY >= top && mouseY < top + ROW_HEIGHT;
            if (over || i == selected) {
                graphics.fill(menu.x() + INSET, top, rowRight, top + ROW_HEIGHT,
                        ConfigStyle.argb(ConfigStyle.TEXT, 0.12f));
            }
            ConfigStyle.text(graphics, font, menu.names().get(i), menu.x() + PADDING, top + 2, ConfigStyle.TEXT, 1.0f);
            ConfigStyle.text(graphics, font, menu.ids().get(i), menu.x() + PADDING, top + 2 + font.lineHeight + 1,
                    ConfigStyle.TEXT_ACCENT, 0.8f);
        }
        if (total > rows) {
            int track = menu.height() - INSET * 2;
            int thumb = Math.max(8, track * rows / total);
            int thumbY = menu.y() + INSET + (track - thumb) * first / (total - rows);
            graphics.fill(menu.x() + menu.width() - 4, thumbY, menu.x() + menu.width() - 2, thumbY + thumb,
                    ConfigStyle.argb(ConfigStyle.TEXT, 0.5f));
        }
        graphics.pose().popPose();
    }

    boolean click(Target target, double mouseX, double mouseY) {
        Shown menu = menu(target);
        if (menu == null) return false;
        IdField field = target.field();
        int top = menu.y() + INSET;
        int total = menu.found().size();
        int rows = menu.rows();
        if (mouseX < menu.x() || mouseX >= menu.x() + menu.width() || mouseY < top || mouseY >= top + rows * ROW_HEIGHT) {
            return false;
        }
        field.accept(menu.found().get(field.scroll(total, rows) + (int) ((mouseY - top) / ROW_HEIGHT)));
        return true;
    }

    boolean key(Target target, int keyCode) {
        if (menu(target) == null) return false;
        IdField field = target.field();
        switch (keyCode) {
            case InputConstants.KEY_UP -> field.moveSelection(-1);
            case InputConstants.KEY_DOWN -> field.moveSelection(1);
            case InputConstants.KEY_TAB, InputConstants.KEY_RETURN -> field.acceptSelected();
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean scroll(Target target, double mouseX, double mouseY, double delta) {
        if (!covers(target, mouseX, mouseY)) return false;
        target.field().scrollBy(-(int) Math.signum(delta));
        return true;
    }

    boolean covers(Target target, double mouseX, double mouseY) {
        Shown menu = menu(target);
        return menu != null && mouseX >= menu.x() && mouseX < menu.x() + menu.width()
                && mouseY >= menu.y() && mouseY < menu.y() + menu.height();
    }

    private Shown menu(Target target) {
        if (target == null) return null;
        IdField field = target.field();
        List<String> found = field.suggestions();
        if (found.isEmpty()) return null;
        if (shown == null || shown.field() != field || shown.found() != found
                || shown.fieldX() != field.getX() || shown.fieldY() != field.getY()) {
            shown = build(field, found, target.page());
        }
        return shown;
    }

    private Shown build(IdField field, List<String> found, ScrollPage page) {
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
        int anchorTop = field.getY() - GAP;
        int anchorBottom = field.getY() + field.getHeight() + GAP;
        int room = page.popupRoom(anchorTop, anchorBottom) - INSET * 2;
        int rows = Math.clamp(room / ROW_HEIGHT, 1, Math.clamp(found.size(), 1, ROWS));
        int height = rows * ROW_HEIGHT + INSET * 2;
        int x = Math.clamp(field.getX(), left, Math.max(left, right - width));
        int y = page.popupTop(anchorTop, anchorBottom, height);
        return new Shown(field, found, field.getX(), field.getY(), x, y, width, height, rows, names, ids);
    }

    private record Shown(IdField field, List<String> found, int fieldX, int fieldY, int x, int y, int width, int height,
            int rows, List<String> names, List<String> ids) {}
}
