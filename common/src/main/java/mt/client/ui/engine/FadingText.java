package mt.client.ui.engine;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.lwjgl.opengl.GL14;

import java.util.HashMap;
import java.util.Map;

public final class FadingText {
    private static final float SHADER_CUTOFF = 0.1f;
    private static final int WHITE = 0xFFFFFF;
    private static final int OPAQUE = 0xFF000000;
    private static final int BUFFER_BYTES = 1536;

    private static final MultiBufferSource.BufferSource BUFFER = MultiBufferSource.immediate(new ByteBufferBuilder(BUFFER_BYTES));
    private static final Map<RenderType, RenderType> FAINT_TYPES = new HashMap<>();
    private static float faintAlpha;

    private FadingText() {}

    public static void draw(GuiGraphics graphics, Font font, String text, int x, int y, float alpha) {
        int a = RenderUtils.alphaByte(alpha);
        if (a == 0) return;
        if (alpha >= SHADER_CUTOFF) {
            graphics.drawString(font, text, x, y, a << 24 | WHITE, true);
            return;
        }
        graphics.flush();
        faintAlpha = alpha;
        font.drawInBatch(text, x, y, OPAQUE | WHITE, true, graphics.pose().last().pose(),
                type -> BUFFER.getBuffer(FAINT_TYPES.computeIfAbsent(type, FaintType::new)),
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        BUFFER.endBatch();
    }

    private static final class FaintType extends RenderType {
        private FaintType(RenderType text) {
            super("midnightthoughts_faint_text", text.format(), text.mode(), text.bufferSize(), false, false, () -> {
                text.setupRenderState();
                RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.CONSTANT_ALPHA, GlStateManager.DestFactor.ONE_MINUS_CONSTANT_ALPHA,
                        GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
                GL14.glBlendColor(0.0f, 0.0f, 0.0f, faintAlpha);
            }, text::clearRenderState);
        }
    }
}
