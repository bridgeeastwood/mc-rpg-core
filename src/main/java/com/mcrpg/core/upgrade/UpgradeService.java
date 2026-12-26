package com.mcrpg.core.upgrade;

import com.mcrpg.core.coin.*;
import com.mcrpg.core.economy.*;
import com.mcrpg.core.mixin.DeathPlayerListAccess;
import net.minecraft.world.level.storage.LevelResource;
import com.mcrpg.core.item.*;
import com.mcrpg.core.loot.UpgradeMaterial;
import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Coin, material, item and receipt commit together in one checked playerdata transaction. */
public final class UpgradeService {
    public enum Result { UPGRADED, STALE, REPLAY, NOT_ALIVE, INSUFFICIENT_COIN, INSUFFICIENT_MATERIAL }
    public record Preview(UUID token,UpgradeQuote quote,long availableCoin,int availableMaterials){}
    private record Ticket(WeakReference<ServerPlayer> owner,Preview preview,ItemStack item,int slot,long expires){}
    private static final Map<ServerPlayer,Ticket> TICKETS=new WeakHashMap<>();
    private UpgradeService(){}
    private static void serverThread(ServerPlayer p){if(!p.server.isSameThread())throw new IllegalStateException("Upgrade requires server thread");}
    private static boolean alive(ServerPlayer p){return !p.isDeadOrDying()&&!p.isSpectator()&&com.mcrpg.core.revive.PlayerReviveBridge.state(p)==com.mcrpg.core.revive.ReviveLifecycleEvent.State.ALIVE;}
    /** Only the 36 main inventory slots supply materials; equipment/offhand are not consumed. */
    public static int materials(ServerPlayer p){return p.getInventory().items.stream().filter(s->s.is(UpgradeMaterial.ITEM.get())).mapToInt(ItemStack::getCount).sum();}
    private static CoinState wallet(ServerPlayer p){return p.hasData(CoinAttachment.WALLET)?CoinState.fromTag(p.getData(CoinAttachment.WALLET)):CoinState.initial();}
    private static Set<UpgradeReceipts.Step> receipts(ServerPlayer p){return UpgradeReceipts.read(p.hasData(UpgradeAttachments.RECEIPTS)?p.getData(UpgradeAttachments.RECEIPTS):UpgradeReceipts.tag(Set.of()));}
    public static Preview quote(ServerPlayer p){
        serverThread(p);if(!alive(p))throw new IllegalArgumentException("Quote gear while alive");
        var preview=new Preview(UUID.randomUUID(),UpgradeQuote.of(p.getMainHandItem()),wallet(p).balance(),materials(p));
        TICKETS.remove(p); // Respawn can reuse an entity ID; replace the actual weak key.
        TICKETS.put(p,new Ticket(new WeakReference<>(p),preview,p.getMainHandItem().copy(),p.getInventory().selected,(long)p.server.getTickCount()+1200));return preview;
    }
    public static Result confirm(ServerPlayer p,UUID token){
        serverThread(p);var ticket=TICKETS.get(p);
        if(ticket==null||ticket.owner().get()!=p||!ticket.preview().token().equals(token))return Result.STALE;
        TICKETS.remove(p);
        if(!alive(p))return Result.NOT_ALIVE;
        if(p.server.getTickCount()>ticket.expires()||p.getInventory().selected!=ticket.slot()||!ItemStack.matches(p.getMainHandItem(),ticket.item()))return Result.STALE;
        var quote=UpgradeQuote.of(p.getMainHandItem());if(!quote.equals(ticket.preview().quote()))return Result.STALE;
        if(EconomyLedger.claimed(p.serverLevel(),quote.instanceId()))return Result.REPLAY;
        var paid=receipts(p);var wallet=wallet(p);
        var step=new UpgradeReceipts.Step(quote.instanceId(),quote.nextLevel());var ledger=UpgradeLedger.get(p.serverLevel());var entry=ledger.entries.get(step);
        if(paid.contains(step)){
            if(entry!=null&&!entry.committed()&&entry.owner().equals(p.getUUID())){ledger.entries.put(step,new UpgradeLedger.Entry(p.getUUID(),true));UpgradeLedger.checkpoint(p.serverLevel());}
            return Result.REPLAY;
        }
        if(entry!=null&&(entry.committed()||!entry.owner().equals(p.getUUID())))return Result.REPLAY;
        var spent=wallet.spend(quote.coins());if(spent.isEmpty())return Result.INSUFFICIENT_COIN;
        if(materials(p)<quote.materials())return Result.INSUFFICIENT_MATERIAL;
        var plan=new ArrayList<>(p.getInventory().items.stream().map(ItemStack::copy).toList());
        int remaining=quote.materials();
        for(var item:plan)if(remaining>0&&item.is(UpgradeMaterial.ITEM.get())){int take=Math.min(remaining,item.getCount());item.shrink(take);remaining-=take;}
        var upgraded=plan.get(ticket.slot());var data=RpgGearPower.data(upgraded).orElseThrow();
        upgraded.set(RpgItemComponents.GEAR_POWER,new RpgGearData(data.schemaVersion(),data.instanceId(),data.basePower(),quote.nextLevel()));RpgGearPower.recalculate(upgraded);
        var nextPaid=new TreeSet<>(paid);nextPaid.add(step);
        var before=p.getInventory().save(new ListTag());int selected=p.getInventory().selected;
        var rawWallet=p.getData(CoinAttachment.WALLET).copy();var rawReceipt=p.hasData(UpgradeAttachments.RECEIPTS)?p.getData(UpgradeAttachments.RECEIPTS).copy():null;
        checkpoint(p);
        ledger.entries.put(step,new UpgradeLedger.Entry(p.getUUID(),false));UpgradeLedger.checkpoint(p.serverLevel());
        try{
            for(int i=0;i<36;i++)p.getInventory().setItem(i,plan.get(i));
            p.setData(CoinAttachment.WALLET,spent.orElseThrow().toTag());p.setData(UpgradeAttachments.RECEIPTS,UpgradeReceipts.tag(nextPaid));
            p.getInventory().setChanged();checkpoint(p);
            ledger.entries.put(step,new UpgradeLedger.Entry(p.getUUID(),true));UpgradeLedger.checkpoint(p.serverLevel());
        }catch(RuntimeException failure){
            try{
                p.getInventory().load(before);p.getInventory().selected=selected;
                p.setData(CoinAttachment.WALLET,rawWallet);if(rawReceipt==null)p.removeData(UpgradeAttachments.RECEIPTS);else p.setData(UpgradeAttachments.RECEIPTS,rawReceipt);p.getInventory().setChanged();checkpoint(p);
                if(entry==null)ledger.entries.remove(step);else ledger.entries.put(step,entry);UpgradeLedger.checkpoint(p.serverLevel());
            }catch(RuntimeException rollback){failure.addSuppressed(rollback);p.server.halt(false);}
            p.inventoryMenu.broadcastChanges();throw failure;
        }
        p.inventoryMenu.broadcastChanges();return Result.UPGRADED;
    }
    /** Same full playerdata readback pattern as 7-2; absent attachments stay absent. */
    public static void checkpoint(ServerPlayer p){
        serverThread(p);wallet(p);receipts(p);
        if(p.hasData(EconomyAttachments.RECEIPTS))EconomyReceipts.read(p.getData(EconomyAttachments.RECEIPTS));
        var expected=p.saveWithoutId(new CompoundTag());((DeathPlayerListAccess)p.server.getPlayerList()).rpgcore$save(p);
        try{
            var actual=NbtIo.readCompressed(p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID()+".dat"),NbtAccounter.unlimitedHeap());
            if(!expected.getList("Inventory",Tag.TAG_COMPOUND).equals(actual.getList("Inventory",Tag.TAG_COMPOUND))||expected.getInt("SelectedItemSlot")!=actual.getInt("SelectedItemSlot")||!expected.getCompound("neoforge:attachments").equals(actual.getCompound("neoforge:attachments")))
                throw new IllegalStateException("Upgrade inventory/attachments differ from saved playerdata");
        }catch(Exception failure){throw new IllegalStateException("Upgrade playerdata checkpoint failed; success denied",failure);}
    }
}
