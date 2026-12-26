package com.mcrpg.core.equipment;

import com.mcrpg.core.item.*;
import com.mcrpg.core.revive.PlayerReviveBridge;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.*;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPModifyPlayerData;

/** A mode/selection transaction, never an ItemStack transfer or client-side prediction. */
public final class EquipmentControl {
    private static final Set<ServerPlayer> PERMIT=Collections.newSetFromMap(new IdentityHashMap<>());
    private static final WeakActorState<Boolean> INITIALIZED=new WeakActorState<>();
    private EquipmentControl() {}
    static void initialized(ServerPlayer p){INITIALIZED.put(p,true);}
    public static boolean current(ServerPlayer p) {
        return p!=null && p.server.isSameThread() && p.isAlive() && !p.isRemoved()
                && p.server.getPlayerList().getPlayer(p.getUUID())==p && p.connection!=null
                && p.connection.player==p && p.connection.isAcceptingMessages();
    }
    public static boolean gear(ItemStack s) {
        return s.has(RpgItemComponents.GEAR_POWER) || Arrays.stream(RpgGearSnapshot.Category.values())
                .anyMatch(c->c.weapon()&&c.accepts(BuiltInRegistries.ITEM.getKey(s.getItem())));
    }
    public static boolean safe(ServerPlayer p) {
        if(!current(p)||p.isSpectator()||p.isUsingItem()||p.containerMenu!=p.inventoryMenu
                ||!p.inventoryMenu.getCarried().isEmpty()
                ||ModList.get().isLoaded("playerrevive")&&PlayerReviveBridge.isDowned(p))return false;
        var pp=EpicFightCapabilities.getServerPlayerPatch(p);
        if(pp==null||pp.uninitialized()||pp.getOriginal()!=p)return false;
        var state=pp.getEntityState();var animation=pp.getAnimator().getPlayerFor(null);
        return !state.inaction() && state.canSwitchHoldingItem() && state.canUseItem()
                && !(animation.getRealAnimation().get() instanceof ActionAnimation&&!animation.isEnd())
                && !pp.getSkill(SkillSlots.GUARD).isActivated();
    }
    private static int utility(ServerPlayer p) {
        int previous=p.getInventory().selected;
        if(previous>=1&&previous<=8&&!gear(p.getInventory().getItem(previous)))return previous;
        for(int i=1;i<=8;i++)if(!gear(p.getInventory().getItem(i)))return i;
        return -1;
    }
    public static boolean drawn(Player p) {return EquipmentReservation.drawn(p);}
    public static boolean combat(ServerPlayer p) {
        if(!current(p))return false;
        var pp=EpicFightCapabilities.getServerPlayerPatch(p);
        return current(p)&&!p.isSpectator()
                &&!(ModList.get().isLoaded("playerrevive")&&PlayerReviveBridge.isDowned(p))
                &&EquipmentReservation.active(p)&&drawn(p)&&p.getInventory().selected==0
                &&pp!=null&&!pp.uninitialized()&&pp.isEpicFightMode()&&EquipmentService.validLoadout(p,true);
    }
    /** All native mode entry points, including direct server methods, require this transaction. */
    public static boolean modeAllowed(ServerPlayer p,PlayerPatch.PlayerMode target) {
        if(!p.server.isSameThread())return false;
        return !EquipmentReservation.active(p) || p.server.isSameThread()&&PERMIT.contains(p)
                && (drawn(p)?target==PlayerPatch.PlayerMode.EPICFIGHT&&p.getInventory().selected==0
                            :target==PlayerPatch.PlayerMode.VANILLA&&p.getInventory().selected>=1);
    }
    private static boolean mode(ServerPlayer p,boolean target,int selected) {
        var pp=EpicFightCapabilities.getServerPlayerPatch(p);
        boolean before=drawn(p);int old=p.getInventory().selected;
        EquipmentReservation.setDrawn(p,target);p.getInventory().selected=selected;
        PERMIT.add(p);
        try{pp.toMode(target?PlayerPatch.PlayerMode.EPICFIGHT:PlayerPatch.PlayerMode.VANILLA,false);}
        finally{PERMIT.remove(p);}
        if(pp.isEpicFightMode()!=target){
            EquipmentReservation.setDrawn(p,before);p.getInventory().selected=old;return false;
        }
        p.connection.send(new ClientboundSetCarriedItemPacket(selected));
        pp.modifyLivingMotionByCurrentItem(false);
        EpicFightNetworkManager.sendToAllPlayerTrackingThisEntityWithSelf(
                SPModifyPlayerData.setPlayerMode(p.getId(),pp.getPlayerMode()),p);
        EquipmentAppearance.refresh(p);
        return true;
    }
    public static String activate(ServerPlayer p) {
        if(!safe(p))return EquipmentMessage.BUSY.key();
        if(EquipmentReservation.active(p))return EquipmentMessage.ALREADY_ACTIVE.key();
        var pp=EpicFightCapabilities.getServerPlayerPatch(p);
        if(!pp.isVanillaMode() || ((com.mcrpg.core.mixin.CombatStateAccess)p.getCombatTracker()).rpgcore$inCombat()
                ||p.getLastHurtMob()!=null)return EquipmentMessage.ACTIVATE_MINING.key();
        if(!p.getInventory().getItem(0).isEmpty()||!p.getOffhandItem().isEmpty())
            return EquipmentMessage.CLEAR_HANDS.key();
        int selected=utility(p);if(selected<0)return EquipmentMessage.FREE_UTILITY.key();
        if(!EquipmentService.validLoadout(p,false))return EquipmentMessage.INVALID_LOADOUT.key();
        EquipmentReservation.activate(p);
        EquipmentReservation.setDrawn(p,false);p.getInventory().selected=selected;
        INITIALIZED.put(p,true);EquipmentRequests.changed(p);EquipmentReservation.resync(p);
        return EquipmentMessage.ACTIVATED.key();
    }
    public static String toggle(ServerPlayer p) {
        if(!EquipmentReservation.active(p))return EquipmentMessage.INACTIVE.key();
        if(!safe(p))return EquipmentMessage.ACTION_LOCK.key();
        if(!drawn(p)){
            if(!EquipmentService.validLoadout(p,true)||p.getInventory().getItem(0).isEmpty())
                return EquipmentMessage.WEAPON_REQUIRED.key();
            if(!mode(p,true,0))return EquipmentMessage.MODE_REFUSED.key();
        }else{
            int selected=utility(p);if(selected<0)return EquipmentMessage.FREE_UTILITY_SHEATHE.key();
            if(!mode(p,false,selected))return EquipmentMessage.MODE_REFUSED.key();
        }
        // A committed explicit transition supersedes deferred new-actor normalization.
        INITIALIZED.put(p,true);
        EquipmentRequests.changed(p);return drawn(p)?EquipmentMessage.DRAWN.key():EquipmentMessage.SHEATHED.key();
    }
    public static boolean selection(ServerPlayer p,int slot) {
        if(!EquipmentReservation.active(p)||slot<0||slot>8)return false;
        return drawn(p)?slot!=0:slot==0||gear(p.getInventory().getItem(slot))||!safe(p);
    }
    /** Let the stock PlayerRevive interaction validate its own team/item/progress rules; no revive mutation here. */
    public static boolean reviveInteraction(ServerPlayer p,net.minecraft.world.entity.Entity target,net.minecraft.world.InteractionHand hand) {
        return ModList.get().isLoaded("playerrevive")&&hand==net.minecraft.world.InteractionHand.MAIN_HAND
                &&target instanceof ServerPlayer injured&&injured!=p&&injured.serverLevel()==p.serverLevel()
                &&current(injured)&&PlayerReviveBridge.isDowned(injured)&&safe(p);
    }
    public static boolean useDenied(ServerPlayer p,net.minecraft.world.InteractionHand hand) {
        return EquipmentReservation.active(p) && (drawn(p)||hand==net.minecraft.world.InteractionHand.OFF_HAND
                ||p.getInventory().selected==0||gear(p.getMainHandItem())||!safe(p));
    }
    public static void register() {
        NeoForge.EVENT_BUS.addListener((AttackEntityEvent event)->{
            if(event.getEntity() instanceof ServerPlayer p && EquipmentReservation.active(p)&&!combat(p))event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.LeftClickBlock event)->{
            if(event.getEntity() instanceof ServerPlayer p && EquipmentReservation.active(p)
                    &&(drawn(p)||gear(p.getMainHandItem())))event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event)->{
            if(!(event.getEntity() instanceof ServerPlayer p)||!EquipmentReservation.active(p)||!current(p))return;
            if(INITIALIZED.containsKey(p))return;
            var pp=EpicFightCapabilities.getServerPlayerPatch(p);
            if(pp==null||pp.uninitialized())return;
            // New lifecycle always starts sheathed. No saved DRAWN state, stamina assignment or item movement.
            int selected=utility(p);if(selected<0)selected=1;
            if (mode(p, false, selected)) {
                INITIALIZED.put(p, true);
                EquipmentControls.send(p, false, EquipmentMessage.SHEATHED.key());
            }
        });
    }
}
