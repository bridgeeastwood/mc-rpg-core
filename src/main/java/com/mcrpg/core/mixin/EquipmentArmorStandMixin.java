package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentArmorIngress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native Creative copy/split must not duplicate a marked armor identity; reference swaps remain legal. */
@Mixin(ArmorStand.class)
public abstract class EquipmentArmorStandMixin {
    @Inject(method="swapItem",at=@At("HEAD"),cancellable=true)
    private void equipment$armorStand(Player player,EquipmentSlot slot,ItemStack incoming,InteractionHand hand,CallbackInfoReturnable<Boolean> result){
        if(player instanceof ServerPlayer&&EquipmentArmorIngress.markedArmor(incoming)
                &&(incoming.getCount()!=1||player.hasInfiniteMaterials()&&((ArmorStand)(Object)this).getItemBySlot(slot).isEmpty()))
            result.setReturnValue(false);
    }
}
