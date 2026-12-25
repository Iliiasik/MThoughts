package mt.fabric.mixin;

import mt.client.MTClient;
import mt.client.render.SleepOverlayRenderer;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMessagesMixin {

    @Shadow
    private int overlayMessageTime;
    @Shadow
    private int titleTime;

    @Unique
    private int midnightthoughts$overlayMessageTime;
    @Unique
    private int midnightthoughts$titleTime;

    @Inject(method = "render", at = @At("HEAD"))
    private void midnightthoughts$hideMessages(CallbackInfo ci) {
        midnightthoughts$overlayMessageTime = overlayMessageTime;
        midnightthoughts$titleTime = titleTime;
        SleepOverlayRenderer overlay = MTClient.overlay();
        if (overlay != null && overlay.shouldHideHudMessages()) {
            overlayMessageTime = 0;
            titleTime = 0;
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void midnightthoughts$keepMessages(CallbackInfo ci) {
        overlayMessageTime = midnightthoughts$overlayMessageTime;
        titleTime = midnightthoughts$titleTime;
    }
}
