package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentArmorIngress;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cancel before execute: merely returning false from dispenseArmor would eject/consume via fallback. */
@Mixin(DefaultDispenseItemBehavior.class)
public abstract class EquipmentArmorDispenserMixin {
    @Inject(method="dispense",at=@At("HEAD"),cancellable=true)
    private void equipment$armorDispense(BlockSource source,ItemStack stack,CallbackInfoReturnable<ItemStack> result){
        if(EquipmentArmorIngress.markedArmor(stack))result.setReturnValue(stack);
    }
}
