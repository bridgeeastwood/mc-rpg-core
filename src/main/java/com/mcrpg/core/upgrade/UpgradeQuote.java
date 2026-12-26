package com.mcrpg.core.upgrade;

import com.mcrpg.core.item.*;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/** Immutable upgrade quote with per-level prices and a separate half share for each dagger. */
public record UpgradeQuote(UUID instanceId,int currentLevel,int nextLevel,double currentPower,double resultingPower,long coins,int materials) {
    public static long coinCost(int next){if(next<1||next>3)throw new IllegalArgumentException("Unsupported upgrade level");return 20L<<(next-1);}
    public static int materialCost(int next){coinCost(next);return 2*next;}
    public record Cost(long coins,int materials) {}
    /** Preview and confirmation use the same price calculation. */
    public static Cost cost(ItemStack item,int next){
        RpgGearPower.requireLegacy(item);
        RpgGearPower.target(item);var base=new Cost(coinCost(next),materialCost(next));
        return RpgGearPower.exactWeapon(item,"epicfight:iron_dagger")?new Cost(base.coins()/2,base.materials()/2):base;
    }
    private static java.util.List<net.minecraft.world.item.component.ItemAttributeModifiers.Entry> projectModifiers(ItemStack item){
        return item.getAttributeModifiers().modifiers().stream().filter(e->java.util.Arrays.stream(net.minecraft.world.entity.EquipmentSlot.values()).anyMatch(slot->RpgGearPower.modifierId(slot).equals(e.modifier().id()))).toList();
    }
    public static UpgradeQuote of(ItemStack item){
        if(item.isEmpty()||item.getCount()!=1)throw new IllegalArgumentException("Hold exactly one authored gear item");
        RpgGearPower.requireLegacy(item);
        RpgGearPower.target(item);
        var data=RpgGearPower.data(item).orElseThrow(()->new IllegalArgumentException("Gear has no authored power"));
        RpgItemComponents.authoredRarity(item).orElseThrow(()->new IllegalArgumentException("Gear has no authored rarity"));
        if(data.upgradeLevel()==3)throw new IllegalArgumentException("Gear is already at maximum +3");
        var refreshed=item.copy();RpgGearPower.recalculate(refreshed);
        if(!projectModifiers(item).equals(projectModifiers(refreshed)))throw new IllegalArgumentException("Gear power modifiers do not match saved power");
        int next=data.upgradeLevel()+1;var cost=cost(item,next);
        return new UpgradeQuote(data.instanceId(),data.upgradeLevel(),next,RpgGearPower.effectivePower(item,data),
                RpgGearPower.effectivePower(item,new RpgGearData(data.schemaVersion(),data.instanceId(),data.basePower(),next)),cost.coins(),cost.materials());
    }
}
