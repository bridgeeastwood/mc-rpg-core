package com.mcrpg.core.mixin;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPSetStamina;

/** A client resource total/timer flag is not a server-authorized gameplay cause.
 * Native semantic skills, server-local setters, refunds, max clamp, regen and lifecycle
 * remain untouched. Authoritative delivery still uses the native server dirty-data path.
 */
@Mixin(value = EpicFightServerBoundPayloadHandler.class, remap = false)
public interface StaminaAuthorityMixin {
    @Inject(method = "handleSetStamina(Lyesman/epicfight/network/client/CPSetStamina;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
        at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private static void rpgcore$denyClientStamina(CPSetStamina packet, IPayloadContext context, CallbackInfo callback) {
        callback.cancel();
    }
}
