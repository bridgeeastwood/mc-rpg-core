package com.mcrpg.core.death;

import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Pure carried-inventory debit planning. No external stores or mutation; co-saved by reclaim. */
public interface ReclaimPayment {
    String currency();
    long available(List<ItemStack> carried);
    Optional<List<ItemStack>> debit(List<ItemStack> carried, long cost);
}
