package com.mcrpg.core.mixin;
import com.mcrpg.core.client.equipment.EquipmentClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.client.events.engine.ControlEngine;
@Mixin(value=ControlEngine.class,remap=false)
public abstract class EquipmentClientModeMixin {
    @Inject(method="switchMode",at=@At("HEAD"),cancellable=true,remap=false)
    private void equipment$toggle(CallbackInfo ci){
        if(EquipmentClient.active()){EquipmentClient.send(com.mcrpg.core.equipment.EquipmentControls.Action.TOGGLE);ci.cancel();}
    }
}
