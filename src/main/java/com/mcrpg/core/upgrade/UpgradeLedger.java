package com.mcrpg.core.upgrade;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** World-wide identity reservation precedes player mutation; durable receipts bridge acknowledgement interruption. */
public final class UpgradeLedger extends SavedData {
    public static final String KEY="rpgcore_upgrade_steps";
    private static final Set<ServerLevel> VALIDATED=Collections.newSetFromMap(new WeakHashMap<>());
    record Entry(UUID owner,boolean committed) {}
    final Map<UpgradeReceipts.Step,Entry> entries=new TreeMap<>();
    public static Path path(ServerLevel l){return l.getServer().getWorldPath(LevelResource.ROOT).resolve("data/"+KEY+".dat");}
    public static UpgradeLedger get(ServerLevel level){
        var l=level.getServer().overworld();if(!l.getServer().isSameThread())throw new IllegalStateException("Upgrade requires server thread");
        if(!VALIDATED.contains(l)){
            if(Files.exists(path(l)))try{load(NbtIo.readCompressed(path(l),NbtAccounter.unlimitedHeap()).getCompound("data"),l.registryAccess());}
            catch(Exception bad){l.getServer().halt(false);throw new IllegalStateException("Invalid upgrade authority; refusing reset",bad);}
            VALIDATED.add(l);
        }
        return l.getDataStorage().computeIfAbsent(new Factory<>(UpgradeLedger::new,UpgradeLedger::load),KEY);
    }
    /** A saved upgrade history also excludes reintroduced old +0 copies from consumption. */
    public static boolean hasHistory(ServerLevel level,UUID instance){return get(level).entries.keySet().stream().anyMatch(step->step.instance().equals(instance));}
    public static UpgradeLedger load(CompoundTag t,HolderLookup.Provider registry){
        if(!t.contains("version",Tag.TAG_INT)||t.getInt("version")!=1||!(t.get("instances") instanceof ListTag list))throw new IllegalStateException("Invalid upgrade ledger schema");
        var ledger=new UpgradeLedger();for(var v:list){
            if(!(v instanceof CompoundTag e)||!e.hasUUID("instance")||!e.hasUUID("owner")||!e.contains("committed",Tag.TAG_BYTE)||e.getByte("committed")<0||e.getByte("committed")>1)
                throw new IllegalStateException("Invalid consumption entry");
            if(ledger.entries.put(UpgradeReceipts.step(e),new Entry(e.getUUID("owner"),e.getBoolean("committed")))!=null)throw new IllegalStateException("Duplicate upgrade identity");
        }return ledger;
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider registry){
        t.putInt("version",1);var list=new ListTag();entries.forEach((id,entry)->{var e=UpgradeReceipts.entry(id);e.putUUID("owner",entry.owner());e.putBoolean("committed",entry.committed());list.add(e);});t.put("instances",list);return t;
    }
    public static void checkpoint(ServerLevel level){
        var l=level.getServer().overworld();var ledger=get(l);ledger.setDirty();var expected=ledger.save(new CompoundTag(),l.registryAccess());
        try{l.getDataStorage().save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var actual=NbtIo.readCompressed(path(l),NbtAccounter.unlimitedHeap()).getCompound("data");
            if(!actual.equals(expected))throw new IllegalStateException("Upgrade authority differs from disk");load(actual,l.registryAccess());
        }catch(Exception failure){l.getServer().halt(false);throw new IllegalStateException("Upgrade authority checkpoint failed; stopping",failure);}
    }
}
