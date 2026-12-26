package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentArmorIngress;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native helper also refuses before split, including direct callers of this helper. */
@Mixin(ArmorItem.class)
public abstract class EquipmentArmorDispenseHelperMixin {
    @Inject(method="dispenseArmor",at=@At("HEAD"),cancellable=true)
    private static void equipment$armorDispenseHelper(BlockSource source,ItemStack stack,CallbackInfoReturnable<Boolean> result){
        if(EquipmentArmorIngress.markedArmor(stack))result.setReturnValue(false);
    }
}
