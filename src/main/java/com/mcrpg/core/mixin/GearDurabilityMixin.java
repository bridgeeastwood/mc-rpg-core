package com.mcrpg.core.mixin;

import com.mcrpg.core.item.RpgGearDurability;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class GearDurabilityMixin {
    @Inject(method = "isDamageableItem", at = @At("HEAD"), cancellable = true)
    private void rpgcore$noGearWear(CallbackInfoReturnable<Boolean> result) {
        if (RpgGearDurability.protectedGear((ItemStack) (Object) this)) result.setReturnValue(false);
    }

    @Inject(method = "isBarVisible", at = @At("HEAD"), cancellable = true)
    private void rpgcore$noGearWearBar(CallbackInfoReturnable<Boolean> result) {
        if (RpgGearDurability.protectedGear((ItemStack) (Object) this)) result.setReturnValue(false);
    }
}
