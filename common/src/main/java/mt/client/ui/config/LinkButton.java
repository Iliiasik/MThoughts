package mt.client.ui.config;

import mt.client.ui.engine.RenderHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.NotNull;

class LinkButton extends Button {
    private static final float IDLE_ALPHA = 0.75f;

    private final Identifier texture;

    LinkButton(int x, int y, Identifier texture, Component name, String url) {
        super(x, y, ConfigStyle.LINK_WIDTH, ConfigStyle.LINK_HEIGHT, name,
                _ -> Util.getPlatform().openUri(url), DEFAULT_NARRATION);
        this.texture = texture;
    }

    @Override
    protected void extractContents(@NotNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean highlighted = ConfigStyle.highlighted(this);
        int lift = highlighted ? 1 : 0;
        RenderHelper.blitTexture(graphics, texture, getX(), getY() - lift, getWidth(), getHeight(),
                highlighted ? alpha : alpha * IDLE_ALPHA);
    }
}
