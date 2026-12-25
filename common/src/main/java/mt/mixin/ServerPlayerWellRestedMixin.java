package mt.mixin;

import mt.server.WellRestedHolder;
import mt.server.WellRestedMigration;
import mt.server.WellRestedState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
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
    private void midnightthoughts$save(CompoundTag tag, CallbackInfo ci) {
        midnightthoughts$state.write(tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void midnightthoughts$load(CompoundTag tag, CallbackInfo ci) {
        midnightthoughts$state = WellRestedState.read(WellRestedMigration.upgrade(tag));
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void midnightthoughts$restore(ServerPlayer previous, boolean keepEverything, CallbackInfo ci) {
        midnightthoughts$state = keepEverything
                ? WellRestedState.of(previous).respawned(previous.getHealth())
                : new WellRestedState();
    }
}
