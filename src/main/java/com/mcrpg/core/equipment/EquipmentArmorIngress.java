package com.mcrpg.core.equipment;

import com.mcrpg.core.item.RpgItemComponents;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;

/** Native armor entry is not an alternative authority: marked gear uses EquipmentService.
 * No interception of setItemSlot/load/death, retained stacks, or client-supplied authorization. */
public final class EquipmentArmorIngress {
    private static final ThreadLocal<ServerPlayer> INSPECT = new ThreadLocal<>();
    private EquipmentArmorIngress() {}
    public static boolean marked(ItemStack stack) {
        return !stack.isEmpty() && RpgItemComponents.GEAR_POWER.isBound()
                && (stack.has(RpgItemComponents.GEAR_POWER)||stack.has(RpgItemComponents.RARITY)||stack.has(RpgEquipment.MIN_LEVEL));
    }
    public static boolean markedArmor(ItemStack stack) {
        if(!marked(stack))return false;
        var equipable=Equipable.get(stack);
        return equipable!=null && equipable.getEquipmentSlot().getType()==EquipmentSlot.Type.HUMANOID_ARMOR;
    }
    public static boolean armorSlot(Slot slot) {
        return slot.container instanceof Inventory && EquipmentMove.armor(slot.getContainerSlot());
    }
    public static boolean blocksSlot(Slot slot,ItemStack incoming) {
        if(!armorSlot(slot) || !(slot.container instanceof Inventory inv)
                || !(inv.player instanceof ServerPlayer p) || INSPECT.get()==p)return false;
        return marked(incoming)||marked(slot.getItem());
    }
    public static boolean blocksPickup(Slot slot) {
        // Incomplete legacy metadata has no authoritative identity: allow removal, never silently mint one.
        return blocksSlot(slot,ItemStack.EMPTY)&&slot.getItem().has(RpgItemComponents.GEAR_POWER);
    }
    /** Only the service's native permission QUERY is exempt; no mutating operation is authorized here. */
    static boolean inspect(ServerPlayer player,BooleanSupplier query) {
        if(!player.server.isSameThread())return false;
        var previous=INSPECT.get();INSPECT.set(player);
        try{return query.getAsBoolean();}
        finally{if(previous==null)INSPECT.remove();else INSPECT.set(previous);}
    }
    public static boolean blocksUse(ItemStack incoming,net.minecraft.world.entity.player.Player player) {
        if(!(player instanceof ServerPlayer))return false;
        var equipable=Equipable.get(incoming);
        if(equipable==null || equipable.getEquipmentSlot().getType()!=EquipmentSlot.Type.HUMANOID_ARMOR)return false;
        var slot=player.getEquipmentSlotForItem(incoming);
        return slot.getType()==EquipmentSlot.Type.HUMANOID_ARMOR
                &&(marked(incoming)||marked(player.getItemBySlot(slot)));
    }
    public static boolean blocksClone(ServerPlayer p,net.minecraft.network.protocol.game.ServerboundContainerClickPacket packet) {
        int index=packet.getSlotNum();
        if(packet.getClickType()!=net.minecraft.world.inventory.ClickType.CLONE || index<0||index>=p.containerMenu.slots.size())return false;
        var slot=p.containerMenu.getSlot(index);
        return markedArmor(slot.getItem())||armorSlot(slot)&&marked(slot.getItem());
    }
    public static boolean blocksCreative(ServerPlayer p,net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket packet) {
        if(markedArmor(packet.itemStack()))return true;
        int index=packet.slotNum();
        if(index<0||index>=p.inventoryMenu.slots.size())return false;
        var slot=p.inventoryMenu.getSlot(index);
        // Deny independent source-clear packets too: refusing only the later insertion can lose an item.
        return markedArmor(slot.getItem())||armorSlot(slot)&&(marked(slot.getItem())||marked(packet.itemStack()));
    }
}
