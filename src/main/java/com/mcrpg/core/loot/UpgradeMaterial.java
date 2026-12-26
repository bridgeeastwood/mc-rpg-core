package com.mcrpg.core.loot;
import com.mcrpg.core.RpgCore;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
/** One provisional stackable material; no price, yield or upgrade behavior. */
public final class UpgradeMaterial {
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(RpgCore.MOD_ID);
    public static final DeferredItem<Item> ITEM=ITEMS.registerSimpleItem("upgrade_material",new Item.Properties().stacksTo(64));
    private UpgradeMaterial() {}
    public static void register(IEventBus bus){ITEMS.register(bus);}
}
