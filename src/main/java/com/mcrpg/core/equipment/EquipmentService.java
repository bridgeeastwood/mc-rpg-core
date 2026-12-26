package com.mcrpg.core.equipment;

import com.mcrpg.core.item.RpgGearSnapshot;
import com.mcrpg.core.item.RpgItemComponents;
import com.mcrpg.core.progression.ProgressionService;
import com.mcrpg.core.revive.PlayerReviveBridge;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/**
 * Moves equipment between storage and native hand (0, 40) or armor (36-39) slots.
 * A successful transfer reserves the hand slots for this player.
 */
public final class EquipmentService {
    private EquipmentService() {}
    public enum Result {
        MOVED, INVALID_ACTOR, BUSY, INVALID_ROUTE, STALE_ITEM, OCCUPIED,
        INVALID_GEAR, INVALID_LOADOUT, DUPLICATE_ID, LEVEL_REQUIRED
    }
    public static Result equipMainhand(ServerPlayer player, int storageSlot, UUID expected) {
        return move(player, storageSlot, 0, expected);
    }
    public static Result equipOffhand(ServerPlayer player, int storageSlot, UUID expected) {
        return move(player, storageSlot, 40, expected);
    }
    public static Result unequipMainhand(ServerPlayer player, int storageSlot, UUID expected) {
        return move(player, 0, storageSlot, expected);
    }
    public static Result unequipOffhand(ServerPlayer player, int storageSlot, UUID expected) {
        return move(player, 40, storageSlot, expected);
    }
    /** Exact native armor slot only:36 feet,37 legs,38 chest,39 head. Never swaps occupied slots. */
    public static Result equipArmor(ServerPlayer player, int storageSlot, int armorSlot, UUID expected) {
        if (!EquipmentMove.armor(armorSlot)) return Result.INVALID_ROUTE;
        return move(player,storageSlot,armorSlot,expected);
    }
    public static Result unequipArmor(ServerPlayer player, int armorSlot, int storageSlot, UUID expected) {
        if (!EquipmentMove.armor(armorSlot)) return Result.INVALID_ROUTE;
        return move(player,armorSlot,storageSlot,expected);
    }
    private static int armorSlot(RpgGearSnapshot.Category category) {
        return switch(category) { case BOOTS -> 36; case LEGGINGS -> 37; case CHESTPLATE -> 38; case HELMET -> 39; default -> -1; };
    }
    private static Result move(ServerPlayer p, int from, int to, UUID expected) {
        if (p == null || !p.server.isSameThread() || !p.isAlive() || p.isRemoved()
                || p.server.getPlayerList().getPlayer(p.getUUID()) != p || p.connection == null
                || p.connection.player != p || !p.connection.isAcceptingMessages()) return Result.INVALID_ACTOR;
        var patch = EpicFightCapabilities.getServerPlayerPatch(p);
        if (patch == null || patch.uninitialized() || patch.getOriginal() != p) return Result.INVALID_ACTOR;
        var state = patch.getEntityState();
        var animation = patch.getAnimator().getPlayerFor(null);
        // No invented combat timeout: native combat tracker plus actual skill/animation locks.
        if (p.isSpectator() || ((com.mcrpg.core.mixin.CombatStateAccess) p.getCombatTracker()).rpgcore$inCombat() || p.getLastHurtMob() != null || p.isUsingItem()
                || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()
                || patch.getPlayerMode() != PlayerPatch.PlayerMode.VANILLA
                || p.getInventory().selected < 1 || p.getInventory().selected > 8
                || !p.getMainHandItem().isEmpty() && (p.getMainHandItem().has(RpgItemComponents.GEAR_POWER) || java.util.Arrays.stream(RpgGearSnapshot.Category.values()).anyMatch(c -> c.weapon() && c.accepts(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()))))
                || state.inaction() || !state.canSwitchHoldingItem() || !state.canUseItem()
                || animation.getRealAnimation().get() instanceof ActionAnimation && !animation.isEnd()
                || patch.getSkill(SkillSlots.GUARD).isActivated()
                || ModList.get().isLoaded("playerrevive") && PlayerReviveBridge.isDowned(p)) return Result.BUSY;
        var inv = p.getInventory();
        // Use the actual native ArmorSlot permission, including Curse of Binding and Creative exemption.
        // No blanket armor reservation: vanilla armor routes must remain usable.
        if (EquipmentMove.armor(from) && !EquipmentArmorIngress.inspect(p,()->p.inventoryMenu.getSlot(44-from).mayPickup(p))) return Result.BUSY;
        if (EquipmentMove.armor(to) && EquipmentMove.storage(from)
                && !EquipmentArmorIngress.inspect(p,()->p.inventoryMenu.getSlot(44-to).mayPlace(inv.getItem(from)))) return Result.INVALID_GEAR;
        var result = EquipmentMove.move(new EquipmentMove.Slots<ItemStack>() {
            public ItemStack stack(int slot) { return inv.getItem(slot); }
            public boolean empty(ItemStack stack) { return stack.isEmpty(); }
            public EquipmentMove.Gear gear(ItemStack stack) {
                var data = RpgItemComponents.canonicalData(stack).orElse(null);
                if (data == null) return null;
                if (stack.getCount() != 1) throw new IllegalArgumentException("Count-one gear required");
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                var category = java.util.Arrays.stream(RpgGearSnapshot.Category.values())
                        .filter(c -> c.accepts(id)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Not an equipment weapon"));
                int required = data.snapshot().map(s -> (s.tier() - 1) * 20 + 1)
                        .orElseGet(() -> RpgEquipment.minimumLevel(stack).orElse(1));
                return new EquipmentMove.Gear(data.instanceId(), category.weapon(), category == RpgGearSnapshot.Category.DAGGER, required, armorSlot(category));
            }
            public void put(int slot, ItemStack stack) {
                if (slot == 40) inv.offhand.set(0, stack);
                else if (EquipmentMove.armor(slot)) inv.armor.set(slot-36, stack);
                else inv.items.set(slot, stack);
            }
            public ItemStack emptyStack() { return ItemStack.EMPTY; }
        }, new EquipmentMove.Request(from, to, expected), ProgressionService.get(p).level());
        if (result == EquipmentMove.Result.MOVED) {
            int armor = EquipmentMove.armor(from) ? from : EquipmentMove.armor(to) ? to : -1;
            if (armor >= 0) p.onEquipItem(switch (armor) { case 36 -> net.minecraft.world.entity.EquipmentSlot.FEET; case 37 -> net.minecraft.world.entity.EquipmentSlot.LEGS; case 38 -> net.minecraft.world.entity.EquipmentSlot.CHEST; default -> net.minecraft.world.entity.EquipmentSlot.HEAD; },
                    EquipmentMove.armor(from) ? inv.getItem(to) : ItemStack.EMPTY,
                    EquipmentMove.armor(to) ? inv.getItem(to) : ItemStack.EMPTY);
            EquipmentReservation.activate(p);
            EquipmentRequests.changed(p);
            EquipmentAppearance.refresh(p);
            inv.setChanged();
            p.inventoryMenu.broadcastChanges();
        }
        return Result.valueOf(result.name());
    }

    /** Read-only complete topology/identity preflight for draw and explicit activation. */
    static boolean validLoadout(ServerPlayer p, boolean levels) {
        try {
            var ids=new java.util.HashSet<UUID>();
            for(int i=0;i<=40;i++) {
                var s=p.getInventory().getItem(i);if(s.isEmpty())continue;
                var data=RpgItemComponents.canonicalData(s).orElse(null);if(data==null)continue;
                if(s.getCount()!=1||!ids.add(data.instanceId()))return false;
                var category=java.util.Arrays.stream(RpgGearSnapshot.Category.values())
                        .filter(c->c.accepts(BuiltInRegistries.ITEM.getKey(s.getItem()))).findFirst().orElse(null);
                if(category==null)return false;
                if(i==0&&!category.weapon())return false;
                if(i==40&&category!=RpgGearSnapshot.Category.DAGGER)return false;
                // Native armor can change outside this transfer API; recheck current equipped data at Draw/combat.
                if(EquipmentMove.armor(i)&&armorSlot(category)!=i)return false;
                if(levels&&EquipmentMove.equipment(i)){
                    int required=data.snapshot().map(x->(x.tier()-1)*20+1).orElseGet(()->RpgEquipment.minimumLevel(s).orElse(1));
                    if(ProgressionService.get(p).level()<required)return false;
                }
            }
            var main=p.getInventory().getItem(0);var off=p.getOffhandItem();
            if(!main.isEmpty()&&RpgItemComponents.canonicalData(main).isEmpty())return false;
            return off.isEmpty() || !main.isEmpty()
                    &&RpgItemComponents.canonicalData(off).isPresent()
                    &&RpgGearSnapshot.Category.DAGGER.accepts(BuiltInRegistries.ITEM.getKey(main.getItem()))
                    &&RpgGearSnapshot.Category.DAGGER.accepts(BuiltInRegistries.ITEM.getKey(off.getItem()));
        }catch(IllegalArgumentException malformed){return false;}
    }
}
