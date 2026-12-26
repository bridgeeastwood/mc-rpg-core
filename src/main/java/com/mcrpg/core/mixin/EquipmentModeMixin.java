package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.world.capabilities.entitypatch.player.*;
@Mixin(value=ServerPlayerPatch.class,remap=false)
public abstract class EquipmentModeMixin {
    private ServerPlayerPatch equipment$self(){return (ServerPlayerPatch)(Object)this;}
    @Inject(method="toEpicFightMode(Z)V",at=@At("HEAD"),cancellable=true,remap=false)
    private void equipment$epic(boolean sync,CallbackInfo ci){
        var p=equipment$self().getOriginal();if(p!=null&&!EquipmentControl.modeAllowed(p,PlayerPatch.PlayerMode.EPICFIGHT))ci.cancel();
    }
    @Inject(method="toVanillaMode(Z)V",at=@At("HEAD"),cancellable=true,remap=false)
    private void equipment$vanilla(boolean sync,CallbackInfo ci){
        var p=equipment$self().getOriginal();if(p!=null&&!EquipmentControl.modeAllowed(p,PlayerPatch.PlayerMode.VANILLA))ci.cancel();
    }
    @Inject(method="toEpicFightMode(Z)V",at=@At(value="INVOKE",target="Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;toEpicFightMode(Z)V",shift=At.Shift.AFTER,remap=false),cancellable=true,remap=false)
    private void equipment$epicResult(boolean sync,CallbackInfo ci){
        if(equipment$self().getOriginal()!=null&&EquipmentReservation.active(equipment$self().getOriginal())&&!equipment$self().isEpicFightMode())ci.cancel();
    }
    @Inject(method="toVanillaMode(Z)V",at=@At(value="INVOKE",target="Lyesman/epicfight/world/capabilities/entitypatch/player/PlayerPatch;toVanillaMode(Z)V",shift=At.Shift.AFTER,remap=false),cancellable=true,remap=false)
    private void equipment$vanillaResult(boolean sync,CallbackInfo ci){
        if(equipment$self().getOriginal()!=null&&EquipmentReservation.active(equipment$self().getOriginal())&&!equipment$self().isVanillaMode())ci.cancel();
    }
}
