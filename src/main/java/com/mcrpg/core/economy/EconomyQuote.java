package com.mcrpg.core.economy;

import com.mcrpg.core.item.*;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

/** Coin/material quotes are independent of RpgItemValue and Emerald reclaim. */
public record EconomyQuote(UUID instanceId,RpgRarity rarity,Action action,long coins,int materials) {
    public enum Action { SELL, DISMANTLE }
    public static EconomyQuote of(ItemStack stack,Action action) {
        if(stack.isEmpty()||stack.getCount()!=1)throw new IllegalArgumentException("Hold exactly one authored RPG gear item");
        RpgGearPower.target(stack);
        var data=RpgGearPower.data(stack).orElseThrow(()->new IllegalArgumentException("Ordinary gear has no economy quote"));
        if(data.schemaVersion()!=1||data.upgradeLevel()!=0||!Double.isFinite(data.basePower())||data.basePower()<0)
            throw new IllegalArgumentException("Only valid authored +0 gear is supported");
        var rarity=RpgItemComponents.authoredRarity(stack).orElseThrow(()->new IllegalArgumentException("Authored rarity required"));
        long price=switch(rarity){case COMMON->10;case UNCOMMON->25;case RARE->60;default->throw new IllegalArgumentException("No approved economy value for "+rarity);};
        int yield=switch(rarity){case COMMON->2;case UNCOMMON->4;case RARE->6;default->throw new IllegalArgumentException("Unsupported rarity");};
        return new EconomyQuote(data.instanceId(),rarity,java.util.Objects.requireNonNull(action),action==Action.SELL?price:0,action==Action.DISMANTLE?yield:0);
    }
}
