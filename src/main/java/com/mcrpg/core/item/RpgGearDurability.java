package com.mcrpg.core.item;

import java.util.Arrays;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Read-only durability policy, independent of equip state; never edits old saved components. */
public final class RpgGearDurability {
    private RpgGearDurability() {}

    public static boolean protectedGear(ItemStack stack) {
        // ItemStack is used during bootstrap, before deferred components are bound.
        if (!RpgItemComponents.GEAR_POWER.isBound() || stack.isEmpty() || stack.getCount() != 1) return false;
        try {
            if (RpgItemComponents.canonicalData(stack).isEmpty()) return false;
            var item = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return Arrays.stream(RpgGearSnapshot.Category.values()).anyMatch(category -> category.accepts(item));
        } catch (IllegalArgumentException malformed) {
            // An invalid schema-2/category/rarity combination is not a durability exemption.
            return false;
        }
    }
}
