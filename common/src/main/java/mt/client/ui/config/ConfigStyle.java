package mt.client.ui.config;

import com.mojang.blaze3d.systems.RenderSystem;
import mt.MTConstants;
import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ConfigStyle {
    static final ResourceLocation BUTTON = texture("button");
    static final ResourceLocation BUTTON_HOVER = texture("button_hover");
    static final ResourceLocation CONTROL = texture("control_button");
    static final ResourceLocation MODAL = texture("modal");
    static final ResourceLocation DROP = texture("drop");
    static final ResourceLocation ERROR = texture("error");
    static final ResourceLocation TOOLTIP = texture("tooltip");
    static final ResourceLocation CONTROL_HOVER = texture("control_button_hover");
    static final ResourceLocation SLIDE_AREA = texture("slide_area");
    static final ResourceLocation SLIDER = texture("slider");
    static final ResourceLocation SLIDER_HOVER = texture("slider_hover");
    static final ResourceLocation FIELD = texture("field");
    static final ResourceLocation PAGE_SLIDER = texture("page_slider");
    static final ResourceLocation PAGE_SLIDER_HOVER = texture("page_slider_hover");
    static final ResourceLocation FIELD_ACTIVE = texture("field_active");
    static final ResourceLocation FIELD_HOVER = texture("field_hover");
    static final ResourceLocation CURSEFORGE = texture("curseforge");
    static final ResourceLocation MODRINTH = texture("modrinth");
    static final ResourceLocation MENU_TITLE = texture("menu_title");
    static final ResourceLocation MENU_CONFIG = texture("menu_config");
    static final ResourceLocation DELETE = texture("delete");
    static final ResourceLocation DELETE_HOVER = texture("delete_hover");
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

    private static final int MIN_FONT_ALPHA = 4;
    private static final int TOOLTIP_WIDTH = 220;
    private static final float INACTIVE_PANEL = 0.55f;

    private static Tooltip tooltip;
    private static Component[] tooltipParts;
    private static Tooltip tooltipLines;

    private ConfigStyle() {}

    private static ResourceLocation texture(String name) {
        return MTConstants.id("textures/gui/shared/config/" + name + ".png");
    }

    static boolean highlighted(AbstractWidget widget) {
        return widget.isHovered() || widget.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
    }

    static void panel(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width, int height, float alpha) {
        RenderHelper.blitNineSlice(graphics, texture, x, y, width, height,
                TEXTURE_SIZE, TEXTURE_SIZE, BORDER, 1, alpha);
    }

    static void button(GuiGraphics graphics, int x, int y, int width, int height,
                       boolean highlighted, boolean active, float alpha) {
        panel(graphics, highlighted && active ? BUTTON_HOVER : BUTTON, x, y, width, height,
                active ? alpha : alpha * INACTIVE_PANEL);
    }

    static void pixelArt(GuiGraphics graphics, ResourceLocation texture, float x, float y, int width, int height,
                         float guiPerTexel, float alpha) {
        pixelArt(graphics, texture, x, y, width, height, guiPerTexel, alpha, false);
    }

    static void pixelArt(GuiGraphics graphics, ResourceLocation texture, float x, float y, int width, int height,
                         float guiPerTexel, float alpha, boolean flipped) {
        float guiScale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        int texel = Math.max(1, Math.round(guiPerTexel * guiScale));
        int w = width * texel;
        int h = height * texel;
        graphics.pose().pushPose();
        graphics.pose().scale(1.0f / guiScale, 1.0f / guiScale, 1.0f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
        graphics.blit(texture, Math.round(x * guiScale), Math.round(y * guiScale), w, h,
                0.0f, flipped ? h : 0.0f, w, flipped ? -h : h, w, h);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    static float pixelWidth(int texels, float guiPerTexel) {
        float guiScale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        return texels * Math.max(1, Math.round(guiPerTexel * guiScale)) / guiScale;
    }

    static float textAlpha(boolean active, float alpha) {
        return active ? alpha : alpha * DISABLED;
    }

    static int waveColor(float amount) {
        int r = channel(TEXT >> 16, TITLE_BAR >> 16, amount);
        int g = channel(TEXT >> 8, TITLE_BAR >> 8, amount);
        int b = channel(TEXT, TITLE_BAR, amount);
        return r << 16 | g << 8 | b;
    }

    private static int channel(int from, int to, float amount) {
        int a = from & 0xFF;
        return Math.round(a + ((to & 0xFF) - a) * amount);
    }

    static int argb(int rgb, float alpha) {
        return (RenderUtils.alphaByte(alpha) << 24) | rgb;
    }

    static void text(GuiGraphics graphics, Font font, String text, int x, int y, int rgb, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < MIN_FONT_ALPHA || text.isEmpty()) return;
        graphics.drawString(font, text, x, y, (a << 24) | rgb, false);
    }

    static void text(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a < MIN_FONT_ALPHA) return;
        graphics.drawString(font, text, x, y, (a << 24) | TEXT, false);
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

    static void centered(GuiGraphics graphics, Font font, Fit fit, Component message, int x, int y, int width, int height,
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
