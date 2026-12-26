package com.mcrpg.core.upgrade;
import java.util.*;
import net.minecraft.nbt.*;

/** Private per-instance, per-level replay receipts; no ownership or soulbinding. */
public final class UpgradeReceipts {
    private UpgradeReceipts(){}
    public record Step(UUID instance,int level) implements Comparable<Step>{
        public Step{Objects.requireNonNull(instance);if(level<1||level>3)throw new IllegalArgumentException("Invalid upgrade step");}
        public int compareTo(Step other){int c=instance.compareTo(other.instance);return c==0?Integer.compare(level,other.level):c;}
    }
    public static CompoundTag entry(Step step){var e=new CompoundTag();e.putUUID("instance",step.instance());e.putInt("level",step.level());return e;}
    public static Step step(CompoundTag e){
        if(!e.hasUUID("instance")||!e.contains("level",Tag.TAG_INT))throw new IllegalStateException("Invalid upgrade receipt");
        try{return new Step(e.getUUID("instance"),e.getInt("level"));}catch(IllegalArgumentException bad){throw new IllegalStateException("Invalid upgrade level",bad);}
    }
    public static CompoundTag tag(Set<Step> steps){
        var t=new CompoundTag();t.putInt("version",1);var list=new ListTag();steps.stream().sorted().forEach(s->list.add(entry(s)));t.put("steps",list);return t;
    }
    public static Set<Step> read(Tag raw){
        if(!(raw instanceof CompoundTag t)||!t.contains("version",Tag.TAG_INT)||t.getInt("version")!=1||!(t.get("steps") instanceof ListTag list))
            throw new IllegalStateException("Invalid upgrade receipt schema; saved data retained");
        var steps=new TreeSet<Step>();for(var value:list){
            if(!(value instanceof CompoundTag e)||!steps.add(step(e)))throw new IllegalStateException("Invalid/duplicate upgrade receipt");
        }return Set.copyOf(steps);
    }
}
