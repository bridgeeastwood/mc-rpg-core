package com.mcrpg.core.economy;

import com.mcrpg.core.coin.*;
import com.mcrpg.core.death.DeathInventory;
import com.mcrpg.core.loot.UpgradeMaterial;
import com.mcrpg.core.mixin.DeathPlayerListAccess;
import java.util.*;
import java.lang.ref.WeakReference;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** Exact main-hand transactions on the server thread; no independent CoinService.add checkpoint. */
public final class EconomyService {
    public enum Result { SOLD, DISMANTLED, STALE, CONSUMED, FULL, NOT_ALIVE, OVERFLOW }
    public record Preview(UUID token,EconomyQuote quote) {}
    private record Ticket(WeakReference<ServerPlayer> owner,Preview preview,ItemStack item,int slot,long expires) {}
    private static final Map<ServerPlayer,Ticket> TICKETS=new WeakHashMap<>();
    private EconomyService() {}
    private static void serverThread(ServerPlayer p){if(!p.server.isSameThread())throw new IllegalStateException("Economy requires server thread");}
    private static boolean alive(ServerPlayer p){return !p.isDeadOrDying()&&!p.isSpectator()&&com.mcrpg.core.revive.PlayerReviveBridge.state(p)==com.mcrpg.core.revive.ReviveLifecycleEvent.State.ALIVE;}
    public static Preview quote(ServerPlayer p,EconomyQuote.Action action){
        serverThread(p);if(!alive(p))throw new IllegalArgumentException("Quote gear while alive");
        var preview=new Preview(UUID.randomUUID(),EconomyQuote.of(p.getMainHandItem(),action));
        TICKETS.remove(p); // Entity equality uses IDs, including IDs reused by respawn; replace the actual weak key.
        TICKETS.put(p,new Ticket(new WeakReference<>(p),preview,p.getMainHandItem().copy(),p.getInventory().selected,(long)p.server.getTickCount()+1200));return preview;
    }
    public static Result confirm(ServerPlayer p,UUID token){
        serverThread(p);var ticket=TICKETS.get(p);
        if(ticket==null||ticket.owner().get()!=p||!ticket.preview().token().equals(token))return Result.STALE;
        TICKETS.remove(p); // each confirmation attempt consumes its ticket, including rejected attempts
        if(!alive(p))return Result.NOT_ALIVE;
        if(p.server.getTickCount()>ticket.expires()||p.getInventory().selected!=ticket.slot()||!ItemStack.matches(p.getMainHandItem(),ticket.item()))return Result.STALE;
        var quote=EconomyQuote.of(p.getMainHandItem(),ticket.preview().quote().action());
        if(!quote.equals(ticket.preview().quote()))return Result.STALE;
        if(com.mcrpg.core.upgrade.UpgradeLedger.hasHistory(p.serverLevel(),quote.instanceId()))return Result.CONSUMED;
        var paid=EconomyReceipts.read(p.getData(EconomyAttachments.RECEIPTS));var wallet=CoinService.get(p);
        var ledger=EconomyLedger.get(p.serverLevel());var entry=ledger.entries.get(quote.instanceId());
        if(paid.contains(quote.instanceId())){
            if(entry!=null&&!entry.committed()&&entry.owner().equals(p.getUUID())){ledger.entries.put(quote.instanceId(),new EconomyLedger.Entry(p.getUUID(),true));EconomyLedger.checkpoint(p.serverLevel());}
            return Result.CONSUMED;
        }
        if(entry!=null&&(entry.committed()||!entry.owner().equals(p.getUUID())))return Result.CONSUMED;
        CoinState nextWallet=wallet;
        if(quote.action()==EconomyQuote.Action.SELL){
            try{nextWallet=wallet.creditOnce("economy:sell:"+quote.instanceId(),quote.coins());}catch(IllegalArgumentException overflow){return Result.OVERFLOW;}
            if(nextWallet==wallet)return Result.CONSUMED;
        }
        var before=p.getInventory().save(new ListTag());var selected=p.getInventory().selected;
        var plan=p.getInventory().items.stream().map(ItemStack::copy).toList();
        if(quote.action()==EconomyQuote.Action.DISMANTLE){
            // Reserve output space before consumption: require existing space/merge capacity, never spill ground items.
            var insertion=DeathInventory.insertion(plan,List.of(new ItemStack(UpgradeMaterial.ITEM.get(),quote.materials())),p.getInventory().getMaxStackSize());
            if(insertion.isEmpty())return Result.FULL;plan=insertion.get();
        }
        var rawWallet=p.getData(CoinAttachment.WALLET).copy();var rawReceipt=p.getData(EconomyAttachments.RECEIPTS).copy();
        checkpoint(p); // preflight verifies current inventory AND complete attachment data
        ledger.entries.put(quote.instanceId(),new EconomyLedger.Entry(p.getUUID(),false));EconomyLedger.checkpoint(p.serverLevel());
        try{
            for(int i=0;i<36;i++)p.getInventory().setItem(i,i==selected?ItemStack.EMPTY:plan.get(i));
            var nextPaid=new TreeSet<>(paid);nextPaid.add(quote.instanceId());p.setData(EconomyAttachments.RECEIPTS,EconomyReceipts.tag(nextPaid));
            if(!nextWallet.equals(wallet))p.setData(CoinAttachment.WALLET,nextWallet.toTag());
            p.getInventory().setChanged();checkpoint(p);
            // Final acknowledgement belongs inside the checked rollback boundary too.
            ledger.entries.put(quote.instanceId(),new EconomyLedger.Entry(p.getUUID(),true));EconomyLedger.checkpoint(p.serverLevel());
        }catch(RuntimeException failure){
            try{
                p.getInventory().load(before);p.getInventory().selected=selected;p.setData(EconomyAttachments.RECEIPTS,rawReceipt);
                if(!p.getData(CoinAttachment.WALLET).equals(rawWallet))p.setData(CoinAttachment.WALLET,rawWallet);
                p.getInventory().setChanged();checkpoint(p);
                ledger.entries.remove(quote.instanceId());EconomyLedger.checkpoint(p.serverLevel());
            }catch(RuntimeException rollback){failure.addSuppressed(rollback);p.server.halt(false);}
            p.inventoryMenu.broadcastChanges();throw failure;
        }
        // Durable receipt + prior owner reservation also protect interruption before acknowledgement.
        p.inventoryMenu.broadcastChanges();return quote.action()==EconomyQuote.Action.SELL?Result.SOLD:Result.DISMANTLED;
    }
    /** Exact vanilla inventory, selected slot and all attachments, including Coin/consumption/loot receipts. */
    public static void checkpoint(ServerPlayer p){
        serverThread(p);CoinService.get(p);EconomyReceipts.read(p.getData(EconomyAttachments.RECEIPTS));
        var expected=p.saveWithoutId(new CompoundTag());((DeathPlayerListAccess)p.server.getPlayerList()).rpgcore$save(p);
        try{
            var actual=NbtIo.readCompressed(p.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID()+".dat"),NbtAccounter.unlimitedHeap());
            if(!expected.getList("Inventory",Tag.TAG_COMPOUND).equals(actual.getList("Inventory",Tag.TAG_COMPOUND))||expected.getInt("SelectedItemSlot")!=actual.getInt("SelectedItemSlot")||!expected.getCompound("neoforge:attachments").equals(actual.getCompound("neoforge:attachments")))
                throw new IllegalStateException("Economy inventory/attachments differ from saved playerdata");
        }catch(Exception failure){throw new IllegalStateException("Economy playerdata checkpoint failed; success denied",failure);}
    }
}
