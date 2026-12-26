package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentReservation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Pickup/recipe/pick-block paths bypass Slot.mayPlace. Restrict their searches, not setItem/load/death. */
@Mixin(Inventory.class)
public abstract class EquipmentInventoryMixin {
    private Inventory equipment$self() { return (Inventory)(Object)this; }
    @Inject(method="getFreeSlot",at=@At("HEAD"),cancellable=true)
    private void equipment$free(CallbackInfoReturnable<Integer> ci) {
        var inv=equipment$self(); if(!EquipmentReservation.active(inv))return;
        for(int i=1;i<36;i++)if(inv.getItem(i).isEmpty()){ci.setReturnValue(i);return;}
        ci.setReturnValue(-1);
    }
    @Inject(method="getSlotWithRemainingSpace",at=@At("HEAD"),cancellable=true)
    private void equipment$merge(ItemStack incoming,CallbackInfoReturnable<Integer> ci) {
        var inv=equipment$self(); if(!EquipmentReservation.active(inv))return;
        for(int i=1;i<36;i++) {
            var stack=inv.getItem(i);
            if(!stack.isEmpty() && stack.isStackable() && ItemStack.isSameItemSameComponents(stack,incoming)
                    && stack.getCount()<inv.getMaxStackSize(stack)){ci.setReturnValue(i);return;}
        }
        ci.setReturnValue(-1);
    }
    @Inject(method="add(ILnet/minecraft/world/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true)
    private void equipment$add(int index,ItemStack incoming,CallbackInfoReturnable<Boolean> ci) {
        var inv=equipment$self();
        if(EquipmentReservation.active(inv) && (EquipmentReservation.index(index)
                || EquipmentReservation.alias((net.minecraft.server.level.ServerPlayer)inv.player,incoming)
                || incoming.has(com.mcrpg.core.item.RpgItemComponents.GEAR_POWER) && inv.getFreeSlot()==-1))ci.setReturnValue(false);
    }
    @Inject(method={"findSlotMatchingItem","findSlotMatchingUnusedItem"},at=@At("RETURN"),cancellable=true)
    private void equipment$recipe(ItemStack incoming,CallbackInfoReturnable<Integer> ci) {
        var inv=equipment$self();
        if(EquipmentReservation.active(inv) && ci.getReturnValueI()==0)ci.setReturnValue(-1);
    }
    @Inject(method={"pickSlot"},at=@At("HEAD"),cancellable=true)
    private void equipment$pick(int slot,CallbackInfo ci) {
        if(EquipmentReservation.active(equipment$self()))ci.cancel();
    }
    @Inject(method="setPickedItem",at=@At("HEAD"),cancellable=true)
    private void equipment$picked(ItemStack stack,CallbackInfo ci) {
        if(EquipmentReservation.active(equipment$self()))ci.cancel();
    }
}
