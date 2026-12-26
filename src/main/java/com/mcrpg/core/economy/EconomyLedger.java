package com.mcrpg.core.economy;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;

/** World-wide identity reservation precedes player mutation; durable receipts bridge acknowledgement interruption. */
public final class EconomyLedger extends SavedData {
    public static final String KEY="rpgcore_economy_consumption";
    private static final Set<ServerLevel> VALIDATED=Collections.newSetFromMap(new WeakHashMap<>());
    record Entry(UUID owner,boolean committed) {}
    final Map<UUID,Entry> entries=new TreeMap<>();
    public static Path path(ServerLevel l){return l.getServer().getWorldPath(LevelResource.ROOT).resolve("data/"+KEY+".dat");}
    public static EconomyLedger get(ServerLevel level){
        var l=level.getServer().overworld();if(!l.getServer().isSameThread())throw new IllegalStateException("Economy requires server thread");
        if(!VALIDATED.contains(l)){
            if(Files.exists(path(l)))try{load(NbtIo.readCompressed(path(l),NbtAccounter.unlimitedHeap()).getCompound("data"),l.registryAccess());}
            catch(Exception bad){l.getServer().halt(false);throw new IllegalStateException("Invalid economy authority; refusing reset",bad);}
            VALIDATED.add(l);
        }
        return l.getDataStorage().computeIfAbsent(new Factory<>(EconomyLedger::new,EconomyLedger::load),KEY);
    }
    /** Reserved or consumed identities cannot enter another economy operation. */
    public static boolean claimed(ServerLevel level,UUID instance){return get(level).entries.containsKey(instance);}
    public static EconomyLedger load(CompoundTag t,HolderLookup.Provider registry){
        if(!t.contains("version",Tag.TAG_INT)||t.getInt("version")!=1||!(t.get("instances") instanceof ListTag list))throw new IllegalStateException("Invalid economy ledger schema");
        var ledger=new EconomyLedger();for(var v:list){
            if(!(v instanceof CompoundTag e)||!e.hasUUID("instance")||!e.hasUUID("owner")||!e.contains("committed",Tag.TAG_BYTE)||e.getByte("committed")<0||e.getByte("committed")>1)
                throw new IllegalStateException("Invalid consumption entry");
            if(ledger.entries.put(e.getUUID("instance"),new Entry(e.getUUID("owner"),e.getBoolean("committed")))!=null)throw new IllegalStateException("Duplicate economy identity");
        }return ledger;
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider registry){
        t.putInt("version",1);var list=new ListTag();entries.forEach((id,entry)->{var e=new CompoundTag();e.putUUID("instance",id);e.putUUID("owner",entry.owner());e.putBoolean("committed",entry.committed());list.add(e);});t.put("instances",list);return t;
    }
    public static void checkpoint(ServerLevel level){
        var l=level.getServer().overworld();var ledger=get(l);ledger.setDirty();var expected=ledger.save(new CompoundTag(),l.registryAccess());
        try{l.getDataStorage().save();net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var actual=NbtIo.readCompressed(path(l),NbtAccounter.unlimitedHeap()).getCompound("data");
            if(!actual.equals(expected))throw new IllegalStateException("Economy authority differs from disk");load(actual,l.registryAccess());
        }catch(Exception failure){l.getServer().halt(false);throw new IllegalStateException("Economy authority checkpoint failed; stopping",failure);}
    }
}
