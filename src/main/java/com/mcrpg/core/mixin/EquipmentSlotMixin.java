package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.EquipmentReservation;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Slot.class)
public abstract class EquipmentSlotMixin {
    @Inject(method="mayPlace",at=@At("HEAD"),cancellable=true)
    private void equipment$place(ItemStack stack,CallbackInfoReturnable<Boolean> ci) {
        if(EquipmentReservation.reserved((Slot)(Object)this))ci.setReturnValue(false);
    }
    @Inject(method="mayPickup",at=@At("HEAD"),cancellable=true)
    private void equipment$pickup(Player player,CallbackInfoReturnable<Boolean> ci) {
        if(EquipmentReservation.reserved((Slot)(Object)this))ci.setReturnValue(false);
    }
}
