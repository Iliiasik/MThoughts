package mt.mixin;

import mt.platform.MTPlatform;
import mt.server.WellRestedHolder;
import mt.server.WellRestedState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerWellRestedMixin implements WellRestedHolder {

    @Unique
    private WellRestedState midnightthoughts$state = new WellRestedState();

    @Override
    public WellRestedState midnightthoughts$wellRested() {
        return midnightthoughts$state;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void midnightthoughts$save(ValueOutput output, CallbackInfo ci) {
        midnightthoughts$state.write(output);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void midnightthoughts$load(ValueInput input, CallbackInfo ci) {
        midnightthoughts$state = WellRestedState.read(input);
        MTPlatform.clearLegacyData((ServerPlayer) (Object) this);
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void midnightthoughts$restore(ServerPlayer previous, boolean keepEverything, CallbackInfo ci) {
        midnightthoughts$state = keepEverything
                ? WellRestedState.of(previous).respawned(previous.getHealth())
                : new WellRestedState();
    }
}
