package com.mcrpg.core.equipment;

import com.mcrpg.core.RpgCore;
import com.mcrpg.core.item.RpgItemComponents;
import com.mojang.serialization.Codec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.registries.*;

/** Server-owned opt-in: no migration, ItemStack cache, or second equipment inventory. */
public final class EquipmentReservation {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RpgCore.MOD_ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ENABLED =
            TYPES.register("equipment_reserved", () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL).copyOnDeath().sync((holder,recipient)->true,net.minecraft.network.codec.ByteBufCodecs.BOOL).build());
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> DRAWN =
            TYPES.register("equipment_drawn", () -> AttachmentType.builder(() -> false)
                    .sync((holder,recipient)->true,net.minecraft.network.codec.ByteBufCodecs.BOOL).build());
    public static boolean enabled(net.minecraft.world.entity.player.Player p) {return p.hasData(ENABLED)&&p.getData(ENABLED);}
    static void setDrawn(ServerPlayer p,boolean drawn) {p.setData(DRAWN,drawn);}
    static boolean drawn(net.minecraft.world.entity.player.Player p) {return p.hasData(DRAWN)&&p.getData(DRAWN);}
    private EquipmentReservation() {}
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        EquipmentAppearance.register(bus);
        NeoForge.EVENT_BUS.addListener(EquipmentReservation::swap);
    }
    static void activate(ServerPlayer player) { player.setData(ENABLED, true); EquipmentControl.initialized(player); }
    public static boolean active(ServerPlayer player) {
        return player.server.isSameThread() && player.hasData(ENABLED) && player.getData(ENABLED);
    }
    public static boolean active(Inventory inventory) {
        return inventory.player instanceof ServerPlayer player && active(player);
    }
    public static boolean index(int index) { return index == 0 || index == 40; }
    public static boolean reserved(Slot slot) {
        return slot.container instanceof Inventory inventory && active(inventory) && index(slot.getContainerSlot());
    }
    private static boolean reserved(ServerPlayer player, int menuSlot) {
        return menuSlot >= 0 && menuSlot < player.containerMenu.slots.size()
                && reserved(player.containerMenu.getSlot(menuSlot));
    }
    public static boolean alias(ServerPlayer player, ItemStack incoming) {
        var data = incoming.get(RpgItemComponents.GEAR_POWER);
        if (data == null) return false;
        for (int index : new int[]{0, 40}) {
            var equipped = player.getInventory().getItem(index).get(RpgItemComponents.GEAR_POWER);
            if (equipped != null && data.instanceId().equals(equipped.instanceId())) return true;
        }
        return false;
    }
    public static void resync(ServerPlayer player) {
        player.containerMenu.sendAllDataToRemote();
        player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
    }
    public static boolean click(ServerPlayer player, ServerboundContainerClickPacket packet) {
        if (EquipmentArmorIngress.blocksClone(player,packet)) {resync(player);return true;}
        if (!active(player)) return false;
        // Native thread enforcement precedes this check. Never interpret menu indices as inventory indices.
        boolean deny = reserved(player, packet.getSlotNum())
                || packet.getClickType() == ClickType.SWAP && index(packet.getButtonNum())
                || alias(player, packet.getCarriedItem())
                || packet.getClickType() == ClickType.PICKUP_ALL && alias(player, player.containerMenu.getCarried())
                || packet.getClickType() == ClickType.CLONE && packet.getSlotNum() >= 0
                    && packet.getSlotNum() < player.containerMenu.slots.size()
                    && player.containerMenu.getSlot(packet.getSlotNum()).getItem().has(RpgItemComponents.GEAR_POWER);
        if (deny) resync(player);
        return deny;
    }
    public static boolean creative(ServerPlayer player, ServerboundSetCreativeModeSlotPacket packet) {
        if (EquipmentArmorIngress.blocksCreative(player,packet)) {resync(player);return true;}
        if (!active(player)) return false;
        // Creative packets cannot mint canonical identities, including copies of stored gear.
        boolean deny = packet.itemStack().has(RpgItemComponents.GEAR_POWER)
                || packet.slotNum() >= 0 && packet.slotNum() < player.inventoryMenu.slots.size()
                    && reserved(player.inventoryMenu.getSlot(packet.slotNum()));
        if (deny) resync(player);
        return deny;
    }
    public static boolean selection(ServerPlayer player, int selected) {
        if (!EquipmentControl.selection(player,selected)) return false;
        resync(player); return true;
    }
    public static boolean drop(ServerPlayer player) {
        if (!active(player) || player.getInventory().selected != 0) return false;
        resync(player); return true;
    }
    private static void swap(LivingSwapItemsEvent.Hands event) {
        if (event.getEntity() instanceof ServerPlayer player && active(player)) {
            event.setCanceled(true); resync(player);
        }
    }
}
