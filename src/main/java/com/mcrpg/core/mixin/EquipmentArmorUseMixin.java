package com.mcrpg.core.mixin;

import com.mcrpg.core.equipment.EquipmentArmorIngress;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Before vanilla Equipable.use copies/clears either stack or awards use statistics. */
@Mixin(ItemStack.class)
public abstract class EquipmentArmorUseMixin {
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void equipment$armorUse(Level level,Player player,InteractionHand hand,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> result){
        var stack=(ItemStack)(Object)this;
        if(EquipmentArmorIngress.blocksUse(stack,player))result.setReturnValue(InteractionResultHolder.fail(stack));
    }
}
