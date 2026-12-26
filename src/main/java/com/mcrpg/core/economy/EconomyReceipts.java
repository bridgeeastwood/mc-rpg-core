package com.mcrpg.core.economy;

import java.util.*;
import net.minecraft.nbt.*;

/** Strict private consumed-instance receipts; malformed saved roots are retained and refused. */
public final class EconomyReceipts {
    private EconomyReceipts() {}
    public static CompoundTag tag(Set<UUID> ids) {
        var t=new CompoundTag();t.putInt("version",1);var list=new ListTag();
        ids.stream().sorted().forEach(id->list.add(NbtUtils.createUUID(id)));t.put("consumed",list);return t;
    }
    public static Set<UUID> read(Tag raw) {
        if(!(raw instanceof CompoundTag t)||!t.contains("version",Tag.TAG_INT)||t.getInt("version")!=1||!(t.get("consumed") instanceof ListTag list))
            throw new IllegalStateException("Invalid economy receipt schema; saved data retained");
        var ids=new TreeSet<UUID>();for(var v:list){
            if(!(v instanceof IntArrayTag)||!ids.add(NbtUtils.loadUUID(v)))throw new IllegalStateException("Invalid/duplicate consumed instance receipt");
        }return Set.copyOf(ids);
    }
}
