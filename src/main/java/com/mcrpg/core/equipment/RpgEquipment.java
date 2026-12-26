package com.mcrpg.core.equipment;

import com.mcrpg.core.RpgCore;
import com.mcrpg.core.progression.ProgressionService;
import java.util.OptionalInt;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The persistent minimum RPG level contract; it does not enforce equip or use. */
public final class RpgEquipment {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RpgCore.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MIN_LEVEL =
            COMPONENTS.registerComponentType("min_level", builder -> builder
                    .persistent(ExtraCodecs.POSITIVE_INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    private RpgEquipment() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    public static OptionalInt minimumLevel(ItemStack item) {
        Integer value = item.get(MIN_LEVEL);
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    /** Checks the explicit minimum level against the server-side progression state. */
    public static boolean canUse(ServerPlayer player, ItemStack item) {
        return minimumLevel(item).stream().allMatch(required -> ProgressionService.get(player).level() >= required);
    }

    /** Sets the single item-level field; callers decide when to distribute the item. */
    public static void setMinimumLevel(ItemStack item, int level) {
        if (item.isEmpty()) throw new IllegalArgumentException("Cannot set an RPG level on an empty item");
        if (level < 1) throw new IllegalArgumentException("Minimum RPG level must be at least 1");
        item.set(MIN_LEVEL, level);
    }
}
