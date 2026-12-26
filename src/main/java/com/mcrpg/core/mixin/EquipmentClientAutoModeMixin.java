package com.mcrpg.core.mixin;
import com.mcrpg.core.client.equipment.EquipmentClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
@Mixin(value=LocalPlayerPatch.class,remap=false)
public abstract class EquipmentClientAutoModeMixin {
    @Inject(method={"toEpicFightMode(Z)V","toVanillaMode(Z)V"},at=@At("HEAD"),cancellable=true,remap=false)
    private void equipment$noPrediction(boolean synchronize,CallbackInfo ci){
        if(synchronize&&EquipmentClient.active())ci.cancel();
    }
}
