package com.mcrpg.core.mixin;

import com.mcrpg.core.combat.StaminaPayloadValidation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.EpicFightServerBoundPayloadHandler;
import yesman.epicfight.network.client.CPSetStamina;

/** Reject malformed resource input before native assignment AND timer reset.
 * Trusted setters, skill costs, refunds, regeneration and loading are outside this hook.
 * Finite absolute assignments still require a separate server-authority solution.
 */
@Mixin(value = EpicFightServerBoundPayloadHandler.class, remap = false)
public interface StaminaPayloadValidationMixin {
    @Inject(method = "handleSetStamina(Lyesman/epicfight/network/client/CPSetStamina;Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
        at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private static void rpgcore$validateStamina(CPSetStamina packet, IPayloadContext context, CallbackInfo callback) {
        if (packet == null || !StaminaPayloadValidation.isWellFormed(packet.consumption())) {
            callback.cancel();
        }
    }
}
