package mt.client.ui.summary;

import mt.client.ui.engine.RenderHelper;
import mt.client.ui.engine.RenderUtils;
import mt.integration.mca.McaCompat;
import mt.network.packet.DailySummaryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;

import java.util.List;

public final class CardRenderer {

    private CardRenderer() {}

    public static void render(GuiGraphicsExtractor context, Font font, DailySummaryPacket.PlayerDailySummary player,
            SummaryLayout layout, CardText text, float fadeAlpha, long countElapsed,
            List<HoverArea> areas) {
        renderHead(context, player, layout, fadeAlpha);
        addRewardsArea(player, layout, areas);
        renderClock(context, layout, fadeAlpha, areas);
        renderDaysChip(context, font, layout, text, fadeAlpha);
        StatsPanelRenderer.render(context, font, layout, text, fadeAlpha, countElapsed);
        AchievementRenderer.render(context, player.achievements(), layout, fadeAlpha, areas);
    }

    private static void renderHead(GuiGraphicsExtractor context, DailySummaryPacket.PlayerDailySummary player,
            SummaryLayout layout, float fadeAlpha) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;

        String name = player.playerName();
        if (name == null) return;

        PlayerInfo entry = null;
        for (PlayerInfo info : connection.getOnlinePlayers()) {
            if (name.equals(info.getProfile().name())) {
                entry = info;
                break;
            }
        }
        if (entry == null) return;

        int size = layout.headSize();
        int x = layout.headX();
        int y = layout.headY();

        Identifier skin = McaCompat.headTexture(entry.getProfile().id());
        if (skin == null) skin = entry.getSkin().body().texturePath();
        PlayerFaceExtractor.extractRenderState(context, skin, x, y, size, true, false, RenderHelper.white(fadeAlpha));
    }

    private static void addRewardsArea(DailySummaryPacket.PlayerDailySummary player, SummaryLayout layout,
            List<HoverArea> areas) {
        int size = layout.headSize();
        areas.add(new HoverArea(layout.headX(), layout.headY(), size, size, () -> RewardsTooltip.lines(player)));
    }

    private static void renderClock(GuiGraphicsExtractor context, SummaryLayout layout, float fadeAlpha, List<HoverArea> areas) {
        int x = layout.clockX();
        int y = layout.clockY();
        int width = layout.clockWidth();
        int height = layout.clockHeight();
        RenderHelper.blitTexture(context, SummaryConstants.getClockTexture(), x, y, width, height, fadeAlpha);
        areas.add(new HoverArea(x, y, width, height, ClockTooltip::lines));
    }

    private static void renderDaysChip(GuiGraphicsExtractor context, Font font, SummaryLayout layout, CardText text,
            float fadeAlpha) {
        int x = layout.chipX();
        int y = layout.chipY();
        int width = layout.chipWidth();
        int height = layout.chipHeight();
        float textScale = layout.textScale();

        if (!layout.book()) {
            RenderHelper.blitTexture(context, SummaryConstants.getChipTexture(), x, y, width, height, fadeAlpha);
        }

        ThemeColors.TextStyle style = ThemeColors.current().days();

        RenderUtils.renderScaledText(context, font, text.day,
                RenderUtils.centeredX(x, width, text.dayWidth),
                RenderUtils.centeredTextY(y, height, textScale, style.shadow()),
                style.argb(fadeAlpha), textScale, style.shadow());
    }
}
