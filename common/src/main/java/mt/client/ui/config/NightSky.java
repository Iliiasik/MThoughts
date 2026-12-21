package mt.client.ui.config;

import mt.client.render.OverlayRect;
import mt.client.render.StarField;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

final class NightSky {
    private static final float BASE_W = 1920.0f;
    private static final float BASE_H = 1080.0f;
    private static final int GLOW = 0x3A6BD8;
    private static final float GLOW_ALPHA = 0.12f;
    private static final float GLOW_DEPTH = 0.6f;

    private final StarField stars = new StarField();

    void reset(long now) {
        stars.reset(now);
    }

    void tick(long now) {
        stars.tick(now);
    }

    void render(GuiGraphicsExtractor graphics, int width, int height, List<OverlayRect> content) {
        graphics.fill(0, 0, width, height, ConfigStyle.argb(ConfigStyle.SKY, 1.0f));
        graphics.fillGradient(0, 0, width, Math.round(height * GLOW_DEPTH),
                ConfigStyle.argb(GLOW, GLOW_ALPHA), ConfigStyle.argb(GLOW, 0.0f));
        float scale = Math.min(width / BASE_W, height / BASE_H);
        stars.render(graphics, width, height, content, scale, null, 1.0f);
    }
}
