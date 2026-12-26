package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPAnimatorControl;
@Mixin(value=EpicFightServerBoundPayloadHandler.class,remap=false)
public interface EquipmentEpicIngressMixin {
    @Inject(method={"handleExecuteSkill","handleSkillData","handleAnimationVariablePacket"},at=@At("HEAD"),cancellable=true,remap=false)
    private static void equipment$sheathed(@Coerce Object packet,IPayloadContext context,CallbackInfo ci){
        if(context.player() instanceof ServerPlayer p&&EquipmentReservation.active(p)&&!EquipmentControl.combat(p))ci.cancel();
    }
    @Inject(method="handleAnimatorControl",at=@At("HEAD"),cancellable=true,remap=false)
    private static void equipment$animator(CPAnimatorControl packet,IPayloadContext context,CallbackInfo ci){
        if(context.player() instanceof ServerPlayer p&&EquipmentReservation.active(p)&&!EquipmentAnimation.permits(p,packet))ci.cancel();
    }
}
