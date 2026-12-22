package mt.network.packet;

import mt.network.MTPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.NotNull;

public record SyncConfigPacket(
        int minSlideDisplayTimeMs,
        int maxSlideDisplayTimeMs,
        int fadeInDurationMs,
        int fadeOutDurationMs,
        float overlayOpacity,
        float textOpacity,
        float imageOpacity,
        float specialSlideChance,
        boolean enableOverlay,
        boolean enableImage,
        boolean enableDailySummaryScreen,
        boolean userContentReplaces,
        boolean hideChatWhenSleeping,
        String theme,
        String wellRestedHudPosition,
        String wellRestedHudStyle,
        boolean hideWellRestedHud,
        boolean hideSleepingPlayersHud,
        boolean enableStarDust,
        boolean showSlideProgress,
        boolean hideHudMessagesWhenSleeping,
        float overlayTextScale,
        float overlayImageScale,
        boolean enableSpaceObjects,
        boolean sereneSeasonsIntegration,
        boolean eclipticSeasonsIntegration,
        int overlayFadeInMs,
        int overlayFadeOutMs,
        boolean enableNightmareGlow,
        String sleepingPlayersHudPosition,
        boolean comfortEnabled
) implements MTPacket {
    public static SyncConfigPacket of(mt.config.MidnightThoughtsConfig cfg) {
        mt.config.MidnightThoughtsConfig.SleepOverlaySettings o = cfg.getSleepOverlay();
        mt.config.MidnightThoughtsConfig.UISettings ui = cfg.getUi();
        mt.config.MidnightThoughtsConfig.IntegrationSettings integrations = cfg.getIntegrations();
        return new SyncConfigPacket(
                o.minSlideDisplayTimeMs,
                o.maxSlideDisplayTimeMs,
                o.fadeInDurationMs,
                o.fadeOutDurationMs,
                o.overlayOpacity,
                o.textOpacity,
                o.imageOpacity,
                o.specialSlideChance,
                o.enabled,
                o.enableImage,
                cfg.getSummary().enabled,
                o.userContentReplaces,
                o.hideChatWhenSleeping,
                ui.theme,
                ui.wellRestedHudPosition,
                ui.wellRestedHudStyle,
                ui.hideWellRestedHud,
                ui.hideSleepingPlayersHud,
                o.enableStarDust,
                o.showSlideProgress,
                o.hideHudMessagesWhenSleeping,
                o.textScale,
                o.imageScale,
                o.enableSpaceObjects,
                integrations.sereneSeasons,
                integrations.eclipticSeasons,
                o.overlayFadeInMs,
                o.overlayFadeOutMs,
                o.enableNightmareGlow,
                ui.sleepingPlayersHudPosition,
                cfg.getComfort().enabled
        );
    }

    public static final Type<SyncConfigPacket> TYPE = MTPacket.type("sync_config");
    public static final StreamCodec<FriendlyByteBuf, SyncConfigPacket> CODEC = MTPacket.codec(SyncConfigPacket::read);

    public static SyncConfigPacket read(FriendlyByteBuf buf) {
        return new SyncConfigPacket(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readUtf(),
                buf.readBoolean()
        );
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(minSlideDisplayTimeMs());
        buf.writeVarInt(maxSlideDisplayTimeMs());
        buf.writeVarInt(fadeInDurationMs());
        buf.writeVarInt(fadeOutDurationMs());
        buf.writeFloat(overlayOpacity());
        buf.writeFloat(textOpacity());
        buf.writeFloat(imageOpacity());
        buf.writeFloat(specialSlideChance());
        buf.writeBoolean(enableOverlay());
        buf.writeBoolean(enableImage());
        buf.writeBoolean(enableDailySummaryScreen());
        buf.writeBoolean(userContentReplaces());
        buf.writeBoolean(hideChatWhenSleeping());
        buf.writeUtf(theme());
        buf.writeUtf(wellRestedHudPosition());
        buf.writeUtf(wellRestedHudStyle());
        buf.writeBoolean(hideWellRestedHud());
        buf.writeBoolean(hideSleepingPlayersHud());
        buf.writeBoolean(enableStarDust());
        buf.writeBoolean(showSlideProgress());
        buf.writeBoolean(hideHudMessagesWhenSleeping());
        buf.writeFloat(overlayTextScale());
        buf.writeFloat(overlayImageScale());
        buf.writeBoolean(enableSpaceObjects());
        buf.writeBoolean(sereneSeasonsIntegration());
        buf.writeBoolean(eclipticSeasonsIntegration());
        buf.writeVarInt(overlayFadeInMs());
        buf.writeVarInt(overlayFadeOutMs());
        buf.writeBoolean(enableNightmareGlow());
        buf.writeUtf(sleepingPlayersHudPosition());
        buf.writeBoolean(comfortEnabled());
    }

    @Override
    public @NotNull Type<SyncConfigPacket> type() {
        return TYPE;
    }
}
