package com.mcrpg.core.death;

import java.util.*;
import net.minecraft.world.item.ItemStack;

/** Pure partition/insertion plans. No Inventory.add, drops, or mutation during preflight. */
public final class DeathInventory {
    private DeathInventory() {}
    public record Split(List<DeathRecoveryState.Secured> secured, List<ItemStack> unsecured) {}
    public static boolean securedSlot(int slot) { return slot >= 0 && slot < 41 && (slot < 9 || slot >= 36); }
    public static Split split(List<ItemStack> slots, List<ItemStack> transientItems) {
        if (slots.size() != 41) throw new IllegalArgumentException("Expected 41 inventory entries");
        var secured = new ArrayList<DeathRecoveryState.Secured>();
        var unsecured = new ArrayList<ItemStack>();
        for (int slot = 0; slot < 41; slot++) {
            ItemStack stack = slots.get(slot);
            if (stack.isEmpty()) continue;
            if (securedSlot(slot)) secured.add(new DeathRecoveryState.Secured(slot, stack));
            else unsecured.add(stack.copy());
        }
        transientItems.stream().filter(s -> !s.isEmpty()).forEach(s -> unsecured.add(s.copy()));
        return new Split(List.copyOf(secured), List.copyOf(unsecured));
    }
    /** Main inventory only: recovery never auto-equips armor or fills offhand. */
    public static Optional<List<ItemStack>> insertion(List<ItemStack> inventory, List<ItemStack> payload, int inventoryLimit) {
        return insertion(inventory,payload,inventoryLimit,0);
    }
    /** Recovery-specific lower bound; prefix slots are neither merge nor placement targets. */
    public static Optional<List<ItemStack>> insertion(List<ItemStack> inventory,List<ItemStack> payload,int inventoryLimit,int firstSlot) {
        if(firstSlot!=0&&firstSlot!=1)throw new IllegalArgumentException("Expected main-inventory lower bound0 or1");
        if (inventory.size() != 36) throw new IllegalArgumentException("Expected 36 main slots");
        var result = new ArrayList<>(DeathRecoveryState.copies(inventory));
        for (ItemStack source : payload) {
            ItemStack remaining = source.copy();
            for (int i=firstSlot;i<result.size();i++) {
                ItemStack target=result.get(i);
                if (remaining.isEmpty()) break;
                if (!target.isEmpty() && ItemStack.isSameItemSameComponents(target, remaining)) {
                    int moved = Math.min(remaining.getCount(), Math.max(0, Math.min(inventoryLimit, target.getMaxStackSize()) - target.getCount()));
                    target.grow(moved); remaining.shrink(moved);
                }
            }
            for (int i = firstSlot; i < result.size() && !remaining.isEmpty(); i++) {
                if (result.get(i).isEmpty()) {
                    int moved = Math.min(remaining.getCount(), Math.min(inventoryLimit, remaining.getMaxStackSize()));
                    result.set(i, remaining.copyWithCount(moved)); remaining.shrink(moved);
                }
            }
            if (!remaining.isEmpty()) return Optional.empty();
        }
        return Optional.of(List.copyOf(result));
    }
}
