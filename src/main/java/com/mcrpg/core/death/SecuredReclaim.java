package com.mcrpg.core.death;

import com.mcrpg.core.item.RpgItemValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/** Whole-escrow valuation and original-slot placement, independent of payment currency. */
public final class SecuredReclaim {
    private SecuredReclaim() {}
    public static long cost(List<DeathRecoveryState.Secured> secured) {
        long cost = 0;
        for (var entry : secured) cost = Math.addExact(cost, RpgItemValue.provisionalUnitValue(entry.stack()));
        return cost;
    }
    public static Optional<List<ItemStack>> placement(List<ItemStack> carried,
            List<DeathRecoveryState.Secured> secured, int limit) {
        if (carried.size() != 41) throw new IllegalArgumentException("Expected 41 carried slots");
        var slots = new ArrayList<>(DeathRecoveryState.copies(carried));
        var overflow = new ArrayList<ItemStack>();
        for (var entry : secured) {
            if (slots.get(entry.slot()).isEmpty()) slots.set(entry.slot(), entry.stack());
            else overflow.add(entry.stack());
        }
        var plan = DeathInventory.insertion(slots.subList(0, 36), overflow, limit);
        if (plan.isEmpty()) return Optional.empty();
        for (int i = 0; i < 36; i++) slots.set(i, plan.get().get(i));
        return Optional.of(List.copyOf(slots));
    }
}
