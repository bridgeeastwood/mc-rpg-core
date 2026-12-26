package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentArmorIngress;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pinned ArmorSlot overrides mayPlace; generic Slot injection does not cover it. */
@Mixin(targets="net.minecraft.world.inventory.ArmorSlot")
public abstract class EquipmentArmorSlotMixin {
    @Inject(method="mayPlace",at=@At("HEAD"),cancellable=true)
    private void equipment$armorPlace(ItemStack incoming,CallbackInfoReturnable<Boolean> result){
        if(EquipmentArmorIngress.blocksSlot((Slot)(Object)this,incoming))result.setReturnValue(false);
    }
    @Inject(method="mayPickup",at=@At("HEAD"),cancellable=true)
    private void equipment$armorPickup(Player player,CallbackInfoReturnable<Boolean> result){
        if(EquipmentArmorIngress.blocksPickup((Slot)(Object)this))result.setReturnValue(false);
    }
}
