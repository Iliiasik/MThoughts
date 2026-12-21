package mt.client.ui.config;

import mt.MTConstants;
import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ConfigStyle {
    static final Identifier BUTTON = texture("button");
    static final Identifier BUTTON_HOVER = texture("button_hover");
    static final Identifier CONTROL = texture("control_button");
    static final Identifier MODAL = texture("modal");
    static final Identifier DROP = texture("drop");
    static final Identifier ERROR = texture("error");
    static final Identifier TOOLTIP = texture("tooltip");
    static final Identifier CONTROL_HOVER = texture("control_button_hover");
    static final Identifier SLIDE_AREA = texture("slide_area");
    static final Identifier SLIDER = texture("slider");
    static final Identifier SLIDER_HOVER = texture("slider_hover");
    static final Identifier FIELD = texture("field");
    static final Identifier PAGE_SLIDER = texture("page_slider");
    static final Identifier PAGE_SLIDER_HOVER = texture("page_slider_hover");
    static final Identifier FIELD_ACTIVE = texture("field_active");
    static final Identifier FIELD_HOVER = texture("field_hover");
    static final Identifier CURSEFORGE = texture("curseforge");
    static final Identifier MODRINTH = texture("modrinth");
    static final Identifier MENU_TITLE = texture("menu_title");
    static final Identifier MENU_CONFIG = texture("menu_config");
    static final Identifier DELETE = texture("delete");
    static final Identifier DELETE_HOVER = texture("delete_hover");
    static final int MENU_TEXT_HEIGHT = 24;
    static final int MENU_TITLE_WIDTH = 195;
    static final int MENU_CONFIG_WIDTH = 68;
    static final int DELETE_SIZE = 7;
    static final int DROP_WIDTH = 5;
    static final int DROP_HEIGHT = 3;

    static final int TEXTURE_SIZE = 16;
    static final int FIELD_HEIGHT = 20;
    static final int BORDER = 2;
    static final int SLIDER_WIDTH = 8;
    static final int LINK_WIDTH = 30;
    static final int LINK_HEIGHT = 32;

    static final int TEXT = 0xFFFFFF;
    static final int TEXT_ACCENT = 0x6FC3FF;
    static final int TITLE_BAR = 0x2F5BE0;
    static final int SKY = 0x0A0E3B;
    static final int SKY_DEEP = 0x070E26;
    static final int DIM = 0x050A1A;

    static final float QUIET = 0.55f;
    static final float DISABLED = 0.35f;
    static final float DIM_MS = 150.0f;

    private static final int TOOLTIP_WIDTH = 220;
    private static final float INACTIVE_PANEL = 0.55f;

    private static Tooltip tooltip;
    private static Component[] tooltipParts;
    private static Tooltip tooltipLines;

    private ConfigStyle() {}

    static Identifier field(boolean lit) {
        return lit ? FIELD_HOVER : FIELD;
    }

    private static Identifier texture(String name) {
        return MTConstants.id("textures/gui/shared/config/" + name + ".png");
    }

    static boolean highlighted(AbstractWidget widget) {
        return widget.isHovered() || widget.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
    }

    static void panel(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height, float alpha) {
        RenderHelper.blitNineSlice(graphics, texture, x, y, width, height,
                TEXTURE_SIZE, TEXTURE_SIZE, BORDER, 1, alpha);
    }

    static void button(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
            boolean highlighted, boolean active, float alpha) {
        panel(graphics, highlighted && active ? BUTTON_HOVER : BUTTON, x, y, width, height,
                active ? alpha : alpha * INACTIVE_PANEL);
    }

    static void pixelArt(GuiGraphicsExtractor graphics, Identifier texture, float x, float y, int width, int height,
            float guiPerTexel, float alpha) {
        pixelArt(graphics, texture, x, y, width, height, guiPerTexel, alpha, false);
    }

    static void pixelArt(GuiGraphicsExtractor graphics, Identifier texture, float x, float y, int width, int height,
            float guiPerTexel, float alpha, boolean flipped) {
        float guiScale = RenderUtils.guiScale();
        int texel = Math.max(1, Math.round(guiPerTexel * guiScale));
        int w = width * texel;
        int h = height * texel;
        graphics.pose().pushMatrix();
        graphics.pose().scale(1.0f / guiScale, 1.0f / guiScale);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, Math.round(x * guiScale), Math.round(y * guiScale),
                0.0f, flipped ? h : 0.0f, w, h, w, flipped ? -h : h, w, h, RenderHelper.white(alpha));
        graphics.pose().popMatrix();
    }

    static float pixelWidth(int texels, float guiPerTexel) {
        float guiScale = RenderUtils.guiScale();
        return texels * Math.max(1, Math.round(guiPerTexel * guiScale)) / guiScale;
    }

    static float textAlpha(boolean active, float alpha) {
        return active ? alpha : alpha * DISABLED;
    }

    static int waveColor(float amount) {
        return RenderUtils.mix(TEXT, TITLE_BAR, amount);
    }

    static int argb(int rgb, float alpha) {
        return (RenderUtils.alphaByte(alpha) << 24) | rgb;
    }

    static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int rgb, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < RenderUtils.MIN_FONT_ALPHA || text.isEmpty()) return;
        graphics.text(font, text, x, y, (a << 24) | rgb, false);
    }

    static void text(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, int x, int y, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < RenderUtils.MIN_FONT_ALPHA) return;
        graphics.text(font, text, x, y, (a << 24) | TEXT, false);
    }

    static void requestTooltip(Component... parts) {
        if (!Arrays.equals(parts, tooltipParts)) {
            tooltipParts = parts;
            tooltipLines = split(parts);
        }
        tooltip = tooltipLines;
    }

    record Tooltip(List<FormattedCharSequence> lines, int titleLines) {}

    private static Tooltip split(Component... parts) {
        Font font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = new ArrayList<>();
        int titleLines = -1;
        for (Component part : parts) {
            if (part.getString().isEmpty()) continue;
            lines.addAll(font.split(part, TOOLTIP_WIDTH));
            if (titleLines < 0) titleLines = lines.size();
        }
        return lines.isEmpty() ? null : new Tooltip(lines, titleLines);
    }

    static Tooltip takeTooltip() {
        Tooltip pending = tooltip;
        tooltip = null;
        return pending;
    }

    static void centered(GuiGraphicsExtractor graphics, Font font, Fit fit, Component message, int x, int y, int width, int height,
            float alpha) {
        fit.update(font, message, width - 8);
        text(graphics, font, fit.text(), x + (width - fit.width()) / 2, y + (height - font.lineHeight) / 2 + 1, TEXT, alpha);
    }

    static final class Fit {
        private Object source;
        private int room = -1;
        private String text = "";
        private int width;
        private boolean cut;

        Fit update(Font font, Component source, int room) {
            if (source != this.source || room != this.room) fit(font, source, source.getString(), room);
            return this;
        }

        void update(Font font, String source, int room) {
            if (!source.equals(this.source) || room != this.room) fit(font, source, source, room);
        }

        private void fit(Font font, Object source, String full, int room) {
            this.source = source;
            this.room = room;
            text = RenderUtils.truncateWithEllipsis(font, full, Math.max(1, room));
            width = font.width(text);
            cut = !text.equals(full);
        }

        String text() {
            return text;
        }

        int width() {
            return width;
        }

        boolean cut() {
            return cut;
        }
    }
}
