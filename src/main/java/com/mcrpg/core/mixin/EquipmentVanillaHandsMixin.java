package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.*;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(ItemInHandLayer.class)
public abstract class EquipmentVanillaHandsMixin {
    @Redirect(method="render",require=2,allow=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack equipment$off(LivingEntity entity){
        return entity instanceof Player p&&EquipmentReservation.enabled(p)&&!EquipmentControl.drawn(p)?ItemStack.EMPTY:entity.getOffhandItem();
    }
    @Redirect(method="render",require=2,allow=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack equipment$main(LivingEntity entity){
        return entity instanceof Player p&&EquipmentReservation.enabled(p)&&!EquipmentControl.drawn(p)&&EquipmentControl.gear(p.getMainHandItem())?ItemStack.EMPTY:entity.getMainHandItem();
    }
}
