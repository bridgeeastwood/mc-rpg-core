package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.EquipmentReservation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ServerPlayer.class)
public abstract class EquipmentDropMixin {
    @Inject(method="drop(Z)Z",at=@At("HEAD"),cancellable=true)
    private void equipment$drop(boolean all,CallbackInfoReturnable<Boolean> ci) {
        if(EquipmentReservation.drop((ServerPlayer)(Object)this))ci.setReturnValue(false);
    }
}
