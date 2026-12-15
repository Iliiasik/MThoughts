package mt.client.ui.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import mt.MTConstants;
import mt.client.manager.WellRestedClientState;
import mt.config.MidnightThoughtsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class WellRestedHud {
    private static final List<String> LEVEL_NAMES = List.of("first", "second", "third", "fourth", "fifth");
    private static final Map<String, Textures> STYLES = MidnightThoughtsConfig.HUD_STYLES.stream()
            .collect(Collectors.toMap(Function.identity(), Textures::of));

    private static final int TEX_SCALE_W = 54;
    private static final int TEX_SCALE_H = 9;
    static final int TEX_FILL_W = 50;
    private static final int TEX_FILL_H = 5;
    private static final int TEX_ICON_SIZE = 9;
    private static final int TEX_LEVEL_SIZE = 9;
    private static final int BAR_GUI_H = 9;
    private static final int ICON_GUI_SIZE = 9;
    private static final int LEVEL_GUI_SIZE = 9;
    private static final int GAP = 1;
    private static final int FILL_INSET = 2;

    private static final int MARGIN_SIDE = 4;
    private static final int MARGIN_BOTTOM = 4;

    public static boolean isActive() {
        return WellRestedClientState.isActive()
                && !MidnightThoughtsConfig.getInstance().isHideWellRestedHud();
    }

    public static int airBubbleShift() {
        return isActive() && isBarPosition() ? BAR_GUI_H + 3 : 0;
    }

    private static boolean isBarPosition() {
        return MidnightThoughtsConfig.HUD_POSITION_BAR
                .equals(MidnightThoughtsConfig.getInstance().getWellRestedHudPosition());
    }

    public static void render(GuiGraphics graphics, int screenWidth, int screenHeight) {
        if (!isActive()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        int level = WellRestedClientState.getLevel();
        int ticksRemaining = WellRestedClientState.getTicksRemaining();
        int totalTicks = WellRestedClientState.getTotalTicks();

        boolean isMvp = WellRestedClientState.isMvp();
        Textures textures = textures(MidnightThoughtsConfig.getInstance().getWellRestedHudStyle());
        ResourceLocation activeIcon = isMvp ? textures.mvp() : textures.icon();
        ResourceLocation levelIcon = textures.level(level, isMvp);

        String position = MidnightThoughtsConfig.getInstance().getWellRestedHudPosition();
        int levelSpace = levelIcon == null ? 0 : LEVEL_GUI_SIZE + GAP;
        int totalRight = screenWidth / 2 + 91;

        int hudWidth = ICON_GUI_SIZE + GAP + levelSpace + TEX_SCALE_W;

        int iconX;
        int barY;
        if (isBarPosition()) {
            iconX = totalRight - hudWidth;
            barY = screenHeight - 32 - BAR_GUI_H - 10;
        } else {
            barY = screenHeight - MARGIN_BOTTOM - BAR_GUI_H;
            iconX = MidnightThoughtsConfig.HUD_POSITION_RIGHT.equals(position)
                    ? screenWidth - MARGIN_SIDE - hudWidth
                    : MARGIN_SIDE;
        }

        int levelX = iconX + ICON_GUI_SIZE + GAP;
        int barX = levelX + levelSpace;

        blit(graphics, activeIcon, iconX, barY, ICON_GUI_SIZE, ICON_GUI_SIZE,
                TEX_ICON_SIZE, TEX_ICON_SIZE, TEX_ICON_SIZE, TEX_ICON_SIZE);

        if (levelIcon != null) {
            int levelY = barY + (BAR_GUI_H - LEVEL_GUI_SIZE) / 2;
            blit(graphics, levelIcon, levelX, levelY, LEVEL_GUI_SIZE, LEVEL_GUI_SIZE,
                    TEX_LEVEL_SIZE, TEX_LEVEL_SIZE, TEX_LEVEL_SIZE, TEX_LEVEL_SIZE);
        }

        blit(graphics, textures.scale(), barX, barY, TEX_SCALE_W, BAR_GUI_H,
                TEX_SCALE_W, TEX_SCALE_H, TEX_SCALE_W, TEX_SCALE_H);

        int visibleFillW = fillWidth(ticksRemaining, totalTicks);
        if (visibleFillW > 0) {
            int fillGuiX = barX + FILL_INSET;
            int fillGuiY = barY + (BAR_GUI_H - TEX_FILL_H) / 2;
            blit(graphics, textures.fill(), fillGuiX, fillGuiY, visibleFillW, TEX_FILL_H,
                    visibleFillW, TEX_FILL_H, TEX_FILL_W, TEX_FILL_H);
        }

        RenderSystem.disableBlend();
    }

    static Textures textures(String style) {
        return STYLES.getOrDefault(style, STYLES.get(MidnightThoughtsConfig.HUD_STYLE_MOONLIGHT));
    }

    static int fillWidth(int ticksRemaining, int totalTicks) {
        if (totalTicks <= 0) return 0;
        return Math.round(TEX_FILL_W * Mth.clamp((float) ticksRemaining / totalTicks, 0f, 1f));
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y,
            int guiW, int guiH, int srcW, int srcH, int texW, int texH) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(texture, x, y, guiW, guiH, 0.0f, 0.0f, srcW, srcH, texW, texH);
    }

    record Textures(ResourceLocation icon, ResourceLocation mvp, ResourceLocation scale, ResourceLocation fill,
            List<ResourceLocation> levels) {
        private static Textures of(String style) {
            String folder = "textures/gui/shared/hud/" + style + "/";
            return new Textures(MTConstants.id(folder + "well_rested.png"), MTConstants.id(folder + "mvp.png"),
                    MTConstants.id(folder + "scale.png"), MTConstants.id(folder + "fill.png"),
                    LEVEL_NAMES.stream().map(name -> MTConstants.id(folder + "wr_" + name + "_level.png")).toList());
        }

        ResourceLocation level(int level, boolean mvp) {
            return !mvp && level >= 1 && level <= levels.size() ? levels.get(level - 1) : null;
        }
    }
}
