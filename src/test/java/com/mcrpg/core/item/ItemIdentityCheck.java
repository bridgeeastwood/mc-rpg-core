package com.mcrpg.core.item;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import static com.mcrpg.core.item.RpgGearSnapshot.*;

/** Isolated model proof, not a Minecraft server/client, pickup or disk-atomicity test. */
public final class ItemIdentityCheck {
    static void check(boolean v,String why) { if(!v)throw new AssertionError(why); }
    static void reject(Runnable r) { try { r.run();throw new AssertionError("Accepted invalid data"); } catch(IllegalArgumentException|IllegalStateException|UnsupportedOperationException expected) {} }
    static final UUID OWNER=UUID.randomUUID();
    static RpgGearSnapshot sample(Category c,int ilvl,RpgRarity rarity,boolean flags) {
        var affixes=new ArrayList<Affix>();int count=switch(rarity){case COMMON->0;case UNCOMMON->1;case RARE->2;default->3;};
        double share=c==Category.DAGGER?.5:c.weapon()?1:.25;
        double value=switch(rarity){case COMMON,UNCOMMON->3;case RARE->4;default->6;};
        var pool=c.weapon()?List.of(AffixId.DAMAGE,AffixId.MAX_STAMINA,AffixId.STAMINA_EFFICIENCY):List.of(AffixId.DEFENSE,AffixId.MAX_STAMINA,AffixId.STAMINA_EFFICIENCY);
        for(int n=0;n<count;n++)affixes.add(new Affix(pool.get(n),value*share,flags&&n<count-1));
        var effect=rarity==RpgRarity.LEGENDARY&&(c.weapon()||c==Category.CHESTPLATE)?Optional.of(c.weapon()?Effect.BURNING:Effect.THORNS):Optional.<Effect>empty();
        var material=rarity==RpgRarity.COMMON?(c.weapon()?"stone":"chainmail"):List.of("stone","iron","golden","diamond","netherite").get(rarity.ordinal());
        return new RpgGearSnapshot(c,ResourceLocation.parse((c.weapon()?"epicfight:":"minecraft:")+material+"_"+c.name().toLowerCase(Locale.ROOT)),(ilvl-1)/20+1,ilvl,rarity,.375,affixes,effect,flags,flags,
                new Provenance(OWNER,Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty(),List.of()),Optional.empty());
    }
    static RpgGearSnapshot provenance(RpgGearSnapshot s,Provenance p) { return new RpgGearSnapshot(s.category(),s.baseItem(),s.tier(),s.itemLevel(),s.rarity(),s.qualityRoll(),s.affixes(),s.effect(),s.favorite(),s.bound(),p,Optional.of(new Pickup(12345,612345))); }
    static CompoundTag roundtrip(RpgGearData data) {
        var nbt=(CompoundTag)RpgGearData.CODEC.encodeStart(NbtOps.INSTANCE,data).getOrThrow();var original=nbt.copy();
        check(RpgGearData.CODEC.parse(NbtOps.INSTANCE,nbt).getOrThrow().equals(data),"NBT exact snapshot");
        var inventory=new CompoundTag();var entries=new ListTag();var stack=new CompoundTag();stack.putInt("Slot",8);stack.putInt("count",1);var components=new CompoundTag();components.put("rpgcore:gear_power",nbt.copy());components.putString("thirdparty:opaque","retain exact");stack.put("components",components);entries.add(stack);inventory.put("Inventory",entries);
        var copied=inventory.copy();var read=RpgGearData.CODEC.parse(NbtOps.INSTANCE,copied.getList("Inventory",Tag.TAG_COMPOUND).getCompound(0).getCompound("components").get("rpgcore:gear_power")).getOrThrow();
        check(read.equals(data)&&copied.equals(inventory)&&nbt.equals(original),"simulated inventory/display NBT no mutation");
        var buf=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try { RpgGearData.STREAM_CODEC.encode(buf,data);check(RpgGearData.STREAM_CODEC.decode(buf).equals(data)&&buf.readableBytes()==0,"wire UUID/roll preservation"); } finally {buf.release();}
        return nbt;
    }
    static void invalid(CompoundTag original,java.util.function.Consumer<CompoundTag> mutation) {
        var bad=original.copy();mutation.accept(bad);var frozen=bad.copy();
        check(RpgGearData.CODEC.parse(NbtOps.INSTANCE,bad).error().isPresent(),"negative codec rejected");check(bad.equals(frozen),"invalid payload preserved");
    }
    public static void main(String[] args) {
        var legacy=new RpgGearData(1,UUID.randomUUID(),9.25,3);
        var oldTag=roundtrip(legacy);check(oldTag.getAllKeys().size()==4,"legacy NBT has exactly original fields");
        var oldWire=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        var wire=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);
        try {
            oldWire.writeVarInt(1);oldWire.writeUUID(legacy.instanceId());oldWire.writeDouble(legacy.basePower());oldWire.writeVarInt(3);
            RpgGearData.STREAM_CODEC.encode(wire,legacy);check(oldWire.equals(wire),"schema1 wire byte compatibility");
        } finally {oldWire.release();wire.release();}
        int matrix=0;
        for(var c:Category.values())for(int ilvl:new int[]{1,20,21,40,41,60})for(var rarity:RpgRarity.values()) {
            int tier=(ilvl-1)/20+1;if(rarity.ordinal()<tier-1||rarity.ordinal()>tier+1)continue;
            for(int upgrade:new int[]{0,3})for(boolean flags:new boolean[]{false,true}) {
                var snapshot=sample(c,ilvl,rarity,flags);var gear=new RpgGearData(2,UUID.randomUUID(),7.125,upgrade,Optional.of(snapshot));
                roundtrip(gear);snapshot.validateStackMetadata(snapshot.baseItem(),Optional.of(rarity),1);matrix++;
            }
        }
        var first=new RpgGearData(2,UUID.randomUUID(),5.125,0,Optional.of(sample(Category.DAGGER,1,RpgRarity.COMMON,false)));
        var second=new RpgGearData(2,UUID.randomUUID(),8.75,3,Optional.of(sample(Category.DAGGER,60,RpgRarity.LEGENDARY,true)));
        check(!first.instanceId().equals(second.instanceId())&&first.basePower()!=second.basePower(),"asymmetric independent/single Daggers");roundtrip(first);roundtrip(second);
        var valid=roundtrip(second);
        for(String field:List.of("version","instance_id","base_power","upgrade_level","snapshot"))invalid(valid,t->t.remove(field));
        invalid(valid,t->t.putInt("version",99));invalid(valid,t->t.putDouble("version",2.5));invalid(valid,t->t.getCompound("snapshot").putDouble("item_level",60.5));invalid(valid,t->t.putString("instance_id","invalid"));invalid(valid,t->t.putString("instance_id","1-1-1-1-1"));
        for(double value:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1})invalid(valid,t->t.putDouble("base_power",value));
        invalid(valid,t->t.putInt("upgrade_level",4));
        invalid(valid,t->t.putInt("version",1));
        for(int ilvl:new int[]{0,40,61})invalid(valid,t->t.getCompound("snapshot").putInt("item_level",ilvl));
        invalid(valid,t->t.getCompound("snapshot").putString("rarity","mythic"));
        invalid(valid,t->t.getCompound("snapshot").putString("rarity","common"));
        for(String field:List.of("category","base_item","tier","item_level","rarity","quality_roll","affixes","favorite","bound","provenance","effect"))invalid(valid,t->t.getCompound("snapshot").remove(field));
        invalid(valid,t->t.getCompound("snapshot").putString("category","unknown"));invalid(valid,t->t.getCompound("snapshot").putString("effect","unknown"));
        invalid(valid,t->t.getCompound("snapshot").putString("effect","thorns"));invalid(valid,t->t.getCompound("snapshot").putInt("tier",1));
        invalid(valid,t->t.getCompound("snapshot").putString("base_item","minecraft:iron_helmet"));
        for(double value:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-.1,1.1})invalid(valid,t->t.getCompound("snapshot").putDouble("quality_roll",value));
        invalid(valid,t->{var list=t.getCompound("snapshot").getList("affixes",Tag.TAG_COMPOUND);list.getCompound(1).putString("id",list.getCompound(0).getString("id"));});
        invalid(valid,t->t.getCompound("snapshot").getList("affixes",Tag.TAG_COMPOUND).getCompound(0).putString("id","defense"));
        for(double value:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-1,100})invalid(valid,t->t.getCompound("snapshot").getList("affixes",Tag.TAG_COMPOUND).getCompound(0).putDouble("value",value));
        invalid(valid,t->{for(var a:t.getCompound("snapshot").getList("affixes",Tag.TAG_COMPOUND))((CompoundTag)a).putBoolean("locked",true);});
        reject(()->second.snapshot().orElseThrow().validateStackMetadata(ResourceLocation.parse("minecraft:iron_helmet"),Optional.of(RpgRarity.LEGENDARY),1));
        reject(()->second.snapshot().orElseThrow().validateStackMetadata(second.snapshot().orElseThrow().baseItem(),Optional.empty(),1));
        reject(()->ItemCustody.gearCount(2));
        provenanceTests(first.snapshot().orElseThrow());custodyTests(first.instanceId());
        System.out.println("PASS: "+matrix+" snapshot matrix cases, legacy, NBT/simulated inventory/wire, negatives, frozen provenance and custody/replay/conservation model");
    }
    static void provenanceTests(RpgGearSnapshot sample) {
        var source=ResourceLocation.parse("rpgcore:same_location");var partyA=UUID.randomUUID();var partyB=UUID.randomUUID();var peer=UUID.randomUUID();var runA=UUID.randomUUID();var runB=UUID.randomUUID();
        var members=new ArrayList<>(List.of(OWNER,peer));
        var a=new Provenance(OWNER,Optional.of(partyA),Optional.of(source),Optional.of(runA),Optional.of(Scope.PARTY_ISOLATED),members);
        members.clear();check(a.eligible().equals(List.of(OWNER,peer)),"frozen membership unchanged after party edits");reject(()->a.eligible().add(UUID.randomUUID()));
        var b=new Provenance(peer,Optional.of(partyB),Optional.of(source),Optional.of(runB),Optional.of(Scope.PARTY_ISOLATED),List.of(peer));
        check(!a.run().equals(b.run())&&a.source().equals(b.source()),"two party same location distinct attempts");
        var solo=new Provenance(OWNER,Optional.empty(),Optional.of(source),Optional.of(runA),Optional.of(Scope.OVERWORLD),List.of(OWNER));
        var publicA=new Provenance(OWNER,Optional.of(partyA),Optional.of(source),Optional.of(runA),Optional.of(Scope.PUBLIC_EVENT),List.of(OWNER));
        var publicB=new Provenance(peer,Optional.of(partyB),Optional.of(source),Optional.of(runA),Optional.of(Scope.PUBLIC_EVENT),List.of(peer));
        check(!publicA.rewardOwner().equals(publicB.rewardOwner())&&!publicA.party().equals(publicB.party())&&Collections.disjoint(publicA.eligible(),publicB.eligible()),"public recipient/party isolation");
        for(var p:List.of(a,b,solo,publicA,publicB))roundtrip(new RpgGearData(2,UUID.randomUUID(),5,0,Optional.of(provenance(sample,p))));
        reject(()->new Provenance(OWNER,Optional.of(partyA),Optional.of(source),Optional.empty(),Optional.of(Scope.PUBLIC_EVENT),List.of(OWNER)));
        reject(()->new Provenance(OWNER,Optional.empty(),Optional.of(source),Optional.of(runA),Optional.of(Scope.OVERWORLD),List.of(OWNER,OWNER)));
        reject(()->new Provenance(OWNER,Optional.empty(),Optional.of(source),Optional.of(runA),Optional.of(Scope.OVERWORLD),List.of(peer)));
        reject(()->new Pickup(Long.MAX_VALUE,0));reject(()->new Pickup(100,200));
    }
    static void custodyTests(UUID item) {
        var state=new ItemCustody.State(item,OWNER,ItemCustody.Location.WORLD_ALLOCATION,"run/drop",4);
        var intent=new ItemCustody.Intent(UUID.randomUUID(),state,OWNER,ItemCustody.Location.CARRIED,"slot8");
        var receipt=ItemCustody.request(intent,Optional.empty(),state,true);
        var saved=ItemCustody.Receipt.CODEC.encodeStart(NbtOps.INSTANCE,receipt).getOrThrow();
        var durable=ItemCustody.Receipt.CODEC.parse(NbtOps.INSTANCE,saved).getOrThrow();
        check(durable.equals(receipt)&&ItemCustody.request(intent,Optional.of(durable),receipt.result(),true).equals(receipt),"durable receipt replay no second revision");
        var fixture=new HashMap<UUID,ItemCustody.Receipt>();fixture.put(intent.token(),receipt);
        check(fixture.get(intent.token()).equals(receipt),"repeat returns exact receipt");
        check(ItemCustody.reconcile(intent,Optional.empty(),List.of(state))==ItemCustody.Reconciliation.RETRY_FROM_SOURCE,"failure before commit retains source");
        check(ItemCustody.reconcile(intent,Optional.of(receipt),List.of(receipt.result()))==ItemCustody.Reconciliation.ACKNOWLEDGE_DESTINATION,"receipt-before-ack reconciliation");
        reject(()->ItemCustody.transfer(intent,receipt.result(),true));reject(()->ItemCustody.transfer(intent,state,false));
        reject(()->ItemCustody.transfer(intent,new ItemCustody.State(item,UUID.randomUUID(),state.location(),state.locator(),4),true));
        reject(()->ItemCustody.exclusive(List.of(state,receipt.result())));reject(()->ItemCustody.exclusive(List.of(state,state)));
        check(ItemCustody.reconcile(intent,Optional.of(receipt),List.of(state,receipt.result()))==ItemCustody.Reconciliation.CONFLICT,"duplicate custody conflict");
        check(ItemCustody.reconcile(intent,Optional.empty(),List.of(receipt.result()))==ItemCustody.Reconciliation.CONFLICT,"no receipt cannot assume delivery");
        var conflict=new ItemCustody.Intent(intent.token(),state,UUID.randomUUID(),ItemCustody.Location.STASH,"slot0");
        reject(()->ItemCustody.request(conflict,Optional.of(receipt),receipt.result(),true));
        check(ItemCustody.reconcile(conflict,Optional.of(receipt),List.of(receipt.result()))==ItemCustody.Reconciliation.CONFLICT,"request-token payload conflict");
        reject(()->new ItemCustody.Receipt(intent,state));
        var bad=(CompoundTag)saved.copy();bad.getCompound("result").putLong("revision",99);
        check(ItemCustody.Receipt.CODEC.parse(NbtOps.INSTANCE,bad).error().isPresent(),"inconsistent durable receipt rejected");
        for(var terminal:List.of(ItemCustody.Location.CONSUMED,ItemCustody.Location.EXPIRED))reject(()->new ItemCustody.Intent(UUID.randomUUID(),new ItemCustody.State(item,OWNER,terminal,"terminal",9),OWNER,ItemCustody.Location.CARRIED,"slot8"));
        ItemCustody.gearCount(1);ItemCustody.quantities(List.of(64,12),List.of(40,36));reject(()->ItemCustody.quantities(List.of(64),List.of(65)));
        reject(()->ItemCustody.quantities(List.of(-1),List.of(-1)));
    }
}
