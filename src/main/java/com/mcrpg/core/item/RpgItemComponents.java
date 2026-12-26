package com.mcrpg.core.item;

import com.mcrpg.core.RpgCore;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class RpgItemComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RpgCore.MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RpgRarity>> RARITY =
            COMPONENTS.registerComponentType("rarity", builder -> builder
                    .persistent(RpgRarity.CODEC).networkSynchronized(RpgRarity.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RpgGearData>> GEAR_POWER =
            COMPONENTS.registerComponentType("gear_power", builder -> builder
                    .persistent(RpgGearData.CODEC).networkSynchronized(RpgGearData.STREAM_CODEC));
    /** Strict read-only view; never fills absent legacy fields or edits unknown third-party components. */
    public static Optional<RpgGearData> canonicalData(ItemStack stack) {
        var data=Optional.ofNullable(stack.get(GEAR_POWER));
        data.flatMap(RpgGearData::snapshot).ifPresent(s -> s.validateStackMetadata(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()),
                authoredRarity(stack),stack.getCount()));
        return data;
    }
    private RpgItemComponents() {}
    public static void register(IEventBus bus) { COMPONENTS.register(bus); }
    /** Absence stays distinct from an explicitly authored COMMON. Does not modify the stack. */
    public static Optional<RpgRarity> authoredRarity(ItemStack stack) {
        return Optional.ofNullable(stack.get(RARITY));
    }
    public static void setRarity(ItemStack stack, RpgRarity rarity) {
        if (stack.isEmpty()) throw new IllegalArgumentException("Cannot set rarity on an empty item");
        canonicalData(stack).flatMap(RpgGearData::snapshot).ifPresent(s -> {
            if(s.rarity()!=rarity)throw new IllegalArgumentException("Cannot change frozen schema-2 rarity");
        });
        stack.set(RARITY, Objects.requireNonNull(rarity));
    }
}
