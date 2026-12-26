package com.mcrpg.core.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.resources.ResourceLocation;

/** Inactive schema-2 intrinsic data. UUID/basePower/upgrade remain in RpgGearData, not a second identity. */
public record RpgGearSnapshot(Category category, ResourceLocation baseItem, int tier, int itemLevel,
        RpgRarity rarity, double qualityRoll, List<Affix> affixes, Optional<Effect> effect,
        boolean favorite, boolean bound, Provenance provenance, Optional<Pickup> pickup) {
    static <E extends Enum<E>> Codec<E> ids(Class<E> type) {
        return Codec.STRING.comapFlatMap(s -> {
            for(E e:type.getEnumConstants())if(e.name().toLowerCase(Locale.ROOT).equals(s))return DataResult.success(e);
            return DataResult.error(() -> "Unsupported " + type.getSimpleName() + " ID: " + s);
        }, e -> e.name().toLowerCase(Locale.ROOT));
    }
    static void require(boolean ok,String message) { if(!ok)throw new IllegalArgumentException(message); }
    public enum Category { LONGSWORD, GREATSWORD, SPEAR, DAGGER, HELMET, CHESTPLATE, LEGGINGS, BOOTS;
        public boolean weapon() { return ordinal()<4; }
        public boolean accepts(ResourceLocation id) {
            var materials=weapon()?List.of("stone","iron","golden","diamond","netherite"):List.of("chainmail","iron","golden","diamond","netherite");
            return id.getNamespace().equals(weapon()?"epicfight":"minecraft") && materials.stream().anyMatch(m -> id.getPath().equals(m+"_"+name().toLowerCase(Locale.ROOT)));
        }
    }
    public enum AffixId { DAMAGE, ATTACK_SPEED, IMPACT, ARMOR_NEGATION, STAMINA_EFFICIENCY, MAX_STAMINA,
        DEFENSE, MAX_HEALTH, STAMINA_RECOVERY, STAGGER_RESISTANCE }
    public enum Effect { BURNING, VENOMOUS, VAMPIRIC, BLEEDING, FROSTBOUND, CONCUSSIVE, THORNS, LAST_STAND, BLOODBOUND, ADRENALINE }
    public enum Scope { OVERWORLD, PARTY_ISOLATED, PUBLIC_EVENT }
    /** Values are percentage points, with the approved half/quarter item budget already applied. */
    public record Affix(AffixId id,double value,boolean locked) {
        public static final Codec<Affix> CODEC=RecordCodecBuilder.create(i -> i.group(
            ids(AffixId.class).fieldOf("id").forGetter(Affix::id),Codec.DOUBLE.fieldOf("value").forGetter(Affix::value),
            Codec.BOOL.fieldOf("locked").forGetter(Affix::locked)).apply(i,Affix::new));
        public Affix { Objects.requireNonNull(id);require(Double.isFinite(value)&&value>0,"Invalid affix value"); }
    }
    /** Frozen item-eligible same-party cohort (solo singleton), not all public-event participants. No current-party lookup. */
    public record Provenance(UUID rewardOwner, Optional<UUID> party, Optional<ResourceLocation> source,
            Optional<UUID> run, Optional<Scope> scope, List<UUID> eligible) {
        public static final Codec<Provenance> CODEC=RecordCodecBuilder.create(i -> i.group(
            GearIdentityCodecs.UUID_CODEC.fieldOf("reward_owner").forGetter(Provenance::rewardOwner),
            GearIdentityCodecs.UUID_CODEC.optionalFieldOf("party").forGetter(Provenance::party),
            ResourceLocation.CODEC.optionalFieldOf("source").forGetter(Provenance::source),
            GearIdentityCodecs.UUID_CODEC.optionalFieldOf("run").forGetter(Provenance::run),
            ids(Scope.class).optionalFieldOf("scope").forGetter(Provenance::scope),
            GearIdentityCodecs.UUID_CODEC.listOf().fieldOf("eligible").forGetter(Provenance::eligible)).apply(i,Provenance::new));
        public Provenance {
            Objects.requireNonNull(rewardOwner);Objects.requireNonNull(party);Objects.requireNonNull(source);Objects.requireNonNull(run);Objects.requireNonNull(scope);
            eligible=List.copyOf(eligible);
            require(new HashSet<>(eligible).size()==eligible.size()&&eligible.size()<=4,"Duplicate/oversized frozen membership");
            require(source.isPresent()==run.isPresent()&&run.isPresent()==scope.isPresent(),"Incomplete encounter identity");
            require(party.isEmpty()||run.isPresent(),"Party requires encounter identity");
            require(party.isPresent()||eligible.isEmpty()||eligible.equals(List.of(rewardOwner)),"Solo eligibility cannot include unrelated participants");
            require(scope.orElse(Scope.OVERWORLD)!=Scope.PARTY_ISOLATED||party.isPresent()||eligible.equals(List.of(rewardOwner)),"Isolated solo/party provenance required");
            require(eligible.isEmpty() ? run.isEmpty() : run.isPresent()&&eligible.contains(rewardOwner),"Frozen membership requires run and reward owner");
        }
    }
    /** Absolute timestamps in epoch milliseconds; this data creates no timer or pickup action. */
    public record Pickup(long firstPickupAt,long tradeDeadline) {
        public static final Codec<Pickup> CODEC=RecordCodecBuilder.create(i -> i.group(
            GearIdentityCodecs.LONG.fieldOf("first_pickup_at").forGetter(Pickup::firstPickupAt),GearIdentityCodecs.LONG.fieldOf("trade_deadline").forGetter(Pickup::tradeDeadline)).apply(i,Pickup::new));
        public Pickup { require(firstPickupAt>=0&&firstPickupAt<=Long.MAX_VALUE-600000&&tradeDeadline==firstPickupAt+600000,"Invalid pickup/trade deadline"); }
    }
    public static final Codec<RpgGearSnapshot> CODEC=GearIdentityCodecs.validated(RecordCodecBuilder.create(i -> i.group(
        ids(Category.class).fieldOf("category").forGetter(RpgGearSnapshot::category),ResourceLocation.CODEC.fieldOf("base_item").forGetter(RpgGearSnapshot::baseItem),
        GearIdentityCodecs.INT.fieldOf("tier").forGetter(RpgGearSnapshot::tier),GearIdentityCodecs.INT.fieldOf("item_level").forGetter(RpgGearSnapshot::itemLevel),
        RpgRarity.CODEC.fieldOf("rarity").forGetter(RpgGearSnapshot::rarity),Codec.DOUBLE.fieldOf("quality_roll").forGetter(RpgGearSnapshot::qualityRoll),
        Codec.lazyInitialized(() -> Affix.CODEC).listOf().fieldOf("affixes").forGetter(RpgGearSnapshot::affixes),ids(Effect.class).optionalFieldOf("effect").forGetter(RpgGearSnapshot::effect),
        Codec.BOOL.fieldOf("favorite").forGetter(RpgGearSnapshot::favorite),Codec.BOOL.fieldOf("bound").forGetter(RpgGearSnapshot::bound),
        Codec.lazyInitialized(() -> Provenance.CODEC).fieldOf("provenance").forGetter(RpgGearSnapshot::provenance),Pickup.CODEC.optionalFieldOf("pickup").forGetter(RpgGearSnapshot::pickup)
    ).apply(i,RpgGearSnapshot::new)));
    public void validateStackMetadata(ResourceLocation base,Optional<RpgRarity> authoredRarity,int count) {
        ItemCustody.gearCount(count);
        require(baseItem.equals(base)&&authoredRarity.equals(Optional.of(rarity)),"Canonical snapshot disagrees with stack base/rarity");
    }
    public RpgGearSnapshot {
        Objects.requireNonNull(category);Objects.requireNonNull(baseItem);Objects.requireNonNull(rarity);Objects.requireNonNull(effect);Objects.requireNonNull(provenance);Objects.requireNonNull(pickup);
        affixes=List.copyOf(affixes);
        require(category.accepts(baseItem),"Base item/category mismatch");
        var material=rarity==RpgRarity.COMMON?(category.weapon()?"stone":"chainmail"):List.of("stone","iron","golden","diamond","netherite").get(rarity.ordinal());
        require(baseItem.getPath().equals(material+"_"+category.name().toLowerCase(Locale.ROOT)),"Base visual/rarity mismatch");
        require(tier>=1&&tier<=3&&itemLevel>=(tier-1)*20+1&&itemLevel<=tier*20,"Tier/ilvl mismatch");
        require(rarity.ordinal()>=tier-1&&rarity.ordinal()<=tier+1,"Rarity outside Tier window");
        // Unit interval stores the immutable quality draw only, not an invented power coefficient.
        require(Double.isFinite(qualityRoll)&&qualityRoll>=0&&qualityRoll<=1,"Invalid quality roll");
        int count=switch(rarity){case COMMON->0;case UNCOMMON->1;case RARE->2;default->3;};
        require(affixes.size()==count&&affixes.stream().map(Affix::id).distinct().count()==count,"Affix count/duplicate mismatch");
        require(affixes.stream().filter(Affix::locked).count()<=Math.max(0,count-1),"All affixes locked");
        for(var a:affixes) {
            boolean shared=a.id==AffixId.MAX_STAMINA||a.id==AffixId.STAMINA_EFFICIENCY;
            require(shared||(category.weapon()?a.id.ordinal()<4:a.id.ordinal()>=6),"Affix category mismatch");
            int band=Math.min(2,rarity.ordinal()-1);
            double[][] ranges=switch(a.id){
                case DAMAGE,DEFENSE,MAX_HEALTH,ARMOR_NEGATION -> new double[][]{{2,4},{3,6},{5,8}};
                case ATTACK_SPEED -> new double[][]{{2,3},{3,5},{4,7}};
                case IMPACT,STAGGER_RESISTANCE -> new double[][]{{3,6},{5,9},{7,12}};
                case STAMINA_RECOVERY -> new double[][]{{3,5},{4,8},{6,11}};
                default -> new double[][]{{3,5},{4,7},{6,10}};
            };
            double share=category==Category.DAGGER?.5:category.weapon()?1:.25;
            require(a.value>=ranges[band][0]*share&&a.value<=ranges[band][1]*share,"Affix outside approved range");
        }
        boolean unique=rarity==RpgRarity.LEGENDARY&&(category.weapon()||category==Category.CHESTPLATE);
        require(effect.isPresent()==unique,"Legendary effect eligibility mismatch");
        if(unique)require(category.weapon()?effect.get().ordinal()<6:effect.get().ordinal()>=6,"Effect category mismatch");
    }
}
