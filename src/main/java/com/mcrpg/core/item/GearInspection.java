package com.mcrpg.core.item;
import java.util.*;
import java.math.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
/** Narrow rolled-stat readout shared by tooltip and owner's pending preview. */
public final class GearInspection {
    private GearInspection() {}
    public static List<Component> lines(ItemStack stack){
        var data=RpgGearPower.data(stack);if(data.isEmpty()||data.get().schemaVersion()!=1)return List.of();
        RpgGearPower.Target target;try{target=RpgGearPower.target(stack);}catch(IllegalArgumentException unsupported){return List.of();}
        var d=data.get();var rarity=RpgItemValue.effectiveRarity(stack).id();
        String value=BigDecimal.valueOf(d.basePower()).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return List.of(Component.literal("Rarity: "+Character.toUpperCase(rarity.charAt(0))+rarity.substring(1)),
                Component.literal("Rolled "+(target.attribute().equals(Attributes.ATTACK_DAMAGE)?"Damage":"Defense")+": "+value+" | Upgrade: +"+d.upgradeLevel()+(d.upgradeLevel()==0?"":" | Effective: "+BigDecimal.valueOf(RpgGearPower.effectivePower(stack,d)).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString())));
    }
}
