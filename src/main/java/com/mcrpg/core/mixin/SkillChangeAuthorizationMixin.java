package com.mcrpg.core.mixin;
import com.mcrpg.core.combat.SkillChangeAuthorization;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPChangeSkill;

@Mixin(value=EpicFightServerBoundPayloadHandler.class,remap=false)
public interface SkillChangeAuthorizationMixin {
 @Inject(method="handleChangeSkill(Lyesman/epicfight/network/client/CPChangeSkill;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",at=@At("HEAD"),cancellable=true,require=1,remap=false)
 private static void rpgcore$authorizeSkillChange(CPChangeSkill request,IPayloadContext context,CallbackInfo callback) {
  if(!SkillChangeAuthorization.permits(request,context))callback.cancel();
 }
}