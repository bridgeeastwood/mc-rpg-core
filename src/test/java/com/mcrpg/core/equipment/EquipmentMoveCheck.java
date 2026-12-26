package com.mcrpg.core.equipment;
import java.util.*;
public final class EquipmentMoveCheck {
    record Stack(EquipmentMove.Gear gear, Map<String,String> components) {}
    static int assertions;
    static void check(boolean ok,String label){assertions++;if(!ok)throw new AssertionError(label);}
    static class Inventory implements EquipmentMove.Slots<Stack>{
        final Stack[] slots=new Stack[41];
        public Stack stack(int i){return slots[i];}
        public boolean empty(Stack s){return s==null;}
        public EquipmentMove.Gear gear(Stack s){if(s.components.containsKey("bad"))throw new IllegalArgumentException();return s.gear;}
        public void put(int i,Stack s){slots[i]=s;}
        public Stack emptyStack(){return null;}
    }
    static Stack gear(boolean weapon,boolean dagger,int required){return new Stack(new EquipmentMove.Gear(UUID.randomUUID(),weapon,dagger,required),Map.of("opaque","unchanged"));}
    static EquipmentMove.Result move(Inventory i,int from,int to,int level){return EquipmentMove.move(i,new EquipmentMove.Request(from,to,i.slots[from]==null||i.slots[from].gear==null?UUID.randomUUID():i.slots[from].gear.id()),level);}
    static void denied(Inventory i,int from,int to,UUID id,int level,EquipmentMove.Result result){
        Stack[] before=i.slots.clone();
        check(EquipmentMove.move(i,new EquipmentMove.Request(from,to,id),level)==result,"denial "+result);
        for(int n=0;n<41;n++)check(i.slots[n]==before[n],"no mutation "+n);
    }
    public static void main(String[] args){
        for(int source=1;source<=35;source++){
            var i=new Inventory();var a=gear(true,false,1);i.slots[source]=a;
            check(move(i,source,0,1)==EquipmentMove.Result.MOVED,"equip all35 storage");
            check(i.slots[0]==a&&i.slots[source]==null,"same reference");
            check(move(i,0,source,1)==EquipmentMove.Result.MOVED,"unequip all35");
            check(i.slots[source]==a&&i.slots[0]==null,"exact return");
        }
        for(int from=-1;from<=41;from++)for(int to=-1;to<=41;to++){
            if(EquipmentMove.storage(from)&&EquipmentMove.equipment(to)||EquipmentMove.equipment(from)&&EquipmentMove.storage(to))continue;
            var i=new Inventory();denied(i,from,to,UUID.randomUUID(),60,EquipmentMove.Result.INVALID_ROUTE);
        }
        for(int armor=36;armor<=39;armor++)for(int storage=1;storage<=35;storage++){
            var inv=new Inventory();var item=new Stack(new EquipmentMove.Gear(UUID.randomUUID(),false,false,21,armor),Map.of("opaque","armor"));
            inv.slots[storage]=item;
            denied(inv,storage,armor,item.gear.id(),20,EquipmentMove.Result.LEVEL_REQUIRED);
            for(int wrong=36;wrong<=39;wrong++)if(wrong!=armor)
                denied(inv,storage,wrong,item.gear.id(),21,EquipmentMove.Result.INVALID_GEAR);
            check(move(inv,storage,armor,21)==EquipmentMove.Result.MOVED,"armor category/level boundary");
            check(inv.slots[armor]==item&&inv.slots[storage]==null,"armor exact reference");
            inv.slots[storage]=new Stack(null,Map.of("vanilla","untouched"));
            denied(inv,armor,storage,item.gear.id(),1,EquipmentMove.Result.OCCUPIED);
            inv.slots[storage]=null;
            check(move(inv,armor,storage,1)==EquipmentMove.Result.MOVED&&inv.slots[storage]==item,"armor unequip after downgrade");
            denied(inv,storage,armor,UUID.randomUUID(),21,EquipmentMove.Result.STALE_ITEM);
            inv.slots[armor]=new Stack(null,Map.of("vanilla","armor"));
            denied(inv,storage,armor,item.gear.id(),21,EquipmentMove.Result.OCCUPIED);
        }
        var i=new Inventory();var a=gear(true,true,1);var b=gear(true,true,1);i.slots[9]=a;i.slots[35]=b;
        denied(i,35,40,b.gear.id(),60,EquipmentMove.Result.INVALID_LOADOUT);
        check(move(i,9,0,1)==EquipmentMove.Result.MOVED,"first dagger");
        check(move(i,35,40,1)==EquipmentMove.Result.MOVED,"independent second dagger");
        denied(i,0,9,a.gear.id(),60,EquipmentMove.Result.INVALID_LOADOUT);
        check(move(i,40,35,1)==EquipmentMove.Result.MOVED&&i.slots[35]==b,"offhand first");
        check(move(i,0,9,1)==EquipmentMove.Result.MOVED,"main after offhand");
        i=new Inventory();a=gear(true,false,21);i.slots[1]=a;
        denied(i,1,0,a.gear.id(),20,EquipmentMove.Result.LEVEL_REQUIRED);
        check(move(i,1,0,21)==EquipmentMove.Result.MOVED,"tier2 boundary");
        check(move(i,0,1,1)==EquipmentMove.Result.MOVED,"unequip after downgrade");
        i=new Inventory();a=gear(true,false,41);i.slots[1]=a;denied(i,1,0,a.gear.id(),40,EquipmentMove.Result.LEVEL_REQUIRED);
        check(move(i,1,0,41)==EquipmentMove.Result.MOVED,"tier3 boundary");
        i=new Inventory();a=gear(true,false,1);i.slots[1]=a;
        denied(i,1,0,UUID.randomUUID(),60,EquipmentMove.Result.STALE_ITEM);
        i.slots[0]=gear(true,false,1);denied(i,1,0,a.gear.id(),60,EquipmentMove.Result.OCCUPIED);
        i.slots[0]=null;i.slots[2]=new Stack(a.gear,Map.of("other","components"));denied(i,1,0,a.gear.id(),60,EquipmentMove.Result.DUPLICATE_ID);
        i.slots[2]=new Stack(null,Map.of("bad","malformed"));denied(i,1,0,a.gear.id(),60,EquipmentMove.Result.INVALID_GEAR);
        i.slots[2]=gear(false,false,1);check(move(i,1,0,60)==EquipmentMove.Result.MOVED,"armor stored elsewhere allowed");
        denied(i,2,0,i.slots[2].gear.id(),60,EquipmentMove.Result.OCCUPIED);
        i.slots[0]=null;denied(i,2,0,i.slots[2].gear.id(),60,EquipmentMove.Result.INVALID_GEAR);
        i.slots[0]=gear(true,false,1);i.slots[40]=gear(true,true,1);denied(i,1,0,UUID.randomUUID(),60,EquipmentMove.Result.INVALID_LOADOUT);
        System.out.println("PASS equipment transfer kernel assertions="+assertions+"; references,35 storage,0/40,UUID,tiers,denial conservation; not native/client proof");
    }
}
