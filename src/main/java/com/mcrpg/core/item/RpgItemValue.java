package com.mcrpg.core.item;

import net.minecraft.world.item.ItemStack;

/** Reclaim uses these per-item values independently of Coin prices. */
public final class RpgItemValue {
    private RpgItemValue() {}
    public static RpgRarity effectiveRarity(ItemStack stack) {
        return RpgItemComponents.authoredRarity(stack).orElse(RpgRarity.COMMON);
    }
    /** Value of one item, independent of stack count and min_level; empty stacks have no value. */
    public static long provisionalUnitValue(ItemStack stack) {
        return stack.isEmpty() ? 0 : provisionalRarityUnits(effectiveRarity(stack));
    }
    public static long provisionalRarityUnits(RpgRarity rarity) {
        return switch (rarity) {
            case COMMON -> 1;
            case UNCOMMON -> 2;
            case RARE -> 4;
            case EPIC -> 8;
            case LEGENDARY -> 16;
        };
    }
}
