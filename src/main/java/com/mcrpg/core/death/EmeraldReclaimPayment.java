package com.mcrpg.core.death;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** One emerald per provisional value unit. */
public final class EmeraldReclaimPayment implements ReclaimPayment {
    @Override public String currency() { return "emeralds"; }
    @Override public long available(List<ItemStack> carried) {
        return carried.stream().filter(s -> s.is(Items.EMERALD)).mapToLong(ItemStack::getCount).sum();
    }
    @Override public Optional<List<ItemStack>> debit(List<ItemStack> carried, long cost) {
        if (cost < 0) throw new IllegalArgumentException("Negative reclaim cost");
        if (available(carried) < cost) return Optional.empty();
        var result = new ArrayList<>(DeathRecoveryState.copies(carried));
        long remaining = cost;
        for (ItemStack stack : result) {
            if (remaining == 0) break;
            if (!stack.is(Items.EMERALD)) continue;
            int take = (int) Math.min(remaining, stack.getCount());
            stack.shrink(take); remaining -= take;
        }
        return Optional.of(List.copyOf(result));
    }
}
