package com.mcrpg.core.mixin;

import com.mcrpg.core.death.DeathRecoveryService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Past the cancelable death hook, before inventory drops/Vanishing. No PlayerRevive patch. */
@Mixin(ServerPlayer.class)
public abstract class DeathPlayerMixin {
    @Inject(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;removeEntitiesOnShoulder()V"))
    private void rpgcore$beforeDeathLoot(DamageSource source, CallbackInfo ci) {
        DeathRecoveryService.beforeDrops((ServerPlayer) (Object) this);
    }
    @Inject(method = "die", at = @At("TAIL"))
    private void rpgcore$confirmedDeath(DamageSource source, CallbackInfo ci) {
        DeathRecoveryService.afterDeath((ServerPlayer) (Object) this);
    }
}
