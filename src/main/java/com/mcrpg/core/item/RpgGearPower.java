package com.mcrpg.core.item;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import yesman.epicfight.world.item.LongswordItem;
import yesman.epicfight.world.item.GreatswordItem;

/** Explicit authoring/refresh only; no global combat hooks or automatic modification of ordinary items. */
public final class RpgGearPower {
    private RpgGearPower() {}
    public record Target(Holder<Attribute> attribute, EquipmentSlot slot) {}
    /** Exact accepted iron bases only; no category, regex or future-tier matching. */
    public static boolean exactWeapon(ItemStack stack,String id) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse(id));
    }
    public static Target target(ItemStack stack) {
        if (stack.isEmpty()) throw new IllegalArgumentException("Hold supported gear");
        if (stack.getItem() instanceof LongswordItem || stack.getItem() instanceof GreatswordItem
                || exactWeapon(stack,"epicfight:iron_spear") || exactWeapon(stack,"epicfight:iron_dagger"))
            return new Target(Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
        if (stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() != EquipmentSlot.BODY)
            return new Target(Attributes.ARMOR, armor.getEquipmentSlot());
        throw new IllegalArgumentException("Only Longsword, Greatsword, iron Spear/Dagger and humanoid armor are supported");
    }
    public static ResourceLocation modifierId(EquipmentSlot slot) {
        return ResourceLocation.fromNamespaceAndPath("rpgcore","gear_power/"+slot.getName());
    }
    private static boolean owned(ResourceLocation id) {
        return Arrays.stream(EquipmentSlot.values()).anyMatch(slot -> modifierId(slot).equals(id));
    }
    /** Pristine item contribution, excluding player base attributes and independently authored modifiers. */
    public static double nativeBasePower(ItemStack stack) {
        var target=target(stack);
        return contribution(intrinsicModifiers(new ItemStack(stack.getItem())),target);
    }
    /** Declared component or legacy item defaults; never captures event-derived Epic Fight modifiers. */
    @SuppressWarnings("deprecation")
    public static ItemAttributeModifiers intrinsicModifiers(ItemStack stack) {
        var declared=stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY);
        return declared.modifiers().isEmpty() ? stack.getItem().getDefaultAttributeModifiers() : declared;
    }
    public static double actualItemPower(ItemStack stack) { return contribution(stack.getAttributeModifiers(),target(stack)); }
    private static double contribution(ItemAttributeModifiers modifiers, Target target) {
        double[] sum={0};
        modifiers.forEach(target.slot,(attribute,modifier)->{
            if (attribute.equals(target.attribute) && modifier.operation()==AttributeModifier.Operation.ADD_VALUE) sum[0]+=modifier.amount();
        });return sum[0];
    }
    /** Schema 2 is data-only; legacy mutation cannot discard its snapshot. */
    public static void requireLegacy(ItemStack stack) {
        if(data(stack).filter(d -> d.schemaVersion()!=1).isPresent())throw new IllegalArgumentException("Schema-2 gameplay is not enabled");
    }
    public static Optional<RpgGearData> data(ItemStack stack) { return RpgItemComponents.canonicalData(stack); }
    /** Reauthoring keeps the exact instance identity. Existing upgrades are retained. */
    public static RpgGearData author(ItemStack stack,double resolvedPower) {
        requireLegacy(stack);
        var data=new RpgGearData(1,data(stack).map(RpgGearData::instanceId).orElseGet(UUID::randomUUID),resolvedPower,data(stack).map(RpgGearData::upgradeLevel).orElse(0));
        var modifiers=recalculated(stack,data); // validate and plan before changing either component
        stack.set(RpgItemComponents.GEAR_POWER,data);stack.set(DataComponents.ATTRIBUTE_MODIFIERS,modifiers);return data;
    }
    public static void recalculate(ItemStack stack) {
        requireLegacy(stack);
        var data=data(stack).orElseThrow(()->new IllegalArgumentException("Item has no project gear power"));
        stack.set(DataComponents.ATTRIBUTE_MODIFIERS,recalculated(stack,data));
    }
    /** Resolved intrinsic power, always derived from the original saved roll. */
    public static double effectivePower(ItemStack stack,RpgGearData data) {
        if(data.schemaVersion()!=1)throw new IllegalArgumentException("Schema-2 stat application is not enabled");
        target(stack);
        double increment=upgradeIncrement(stack);
        double power=data.basePower()+increment*data.upgradeLevel();
        if(!Double.isFinite(power))throw new IllegalArgumentException("Effective gear power overflow");
        return power;
    }
    /** Explicit per-item prototype policy; no implicit weapon fallback. */
    public static double upgradeIncrement(ItemStack stack) {
        target(stack);
        if(stack.getItem() instanceof LongswordItem)return .5;
        if(stack.getItem() instanceof GreatswordItem)return 1;
        if(exactWeapon(stack,"epicfight:iron_spear"))return .5;
        if(exactWeapon(stack,"epicfight:iron_dagger"))return .25;
        if(stack.getItem() instanceof ArmorItem)return 1;
        throw new IllegalArgumentException("No upgrade policy for item");
    }
    private static ItemAttributeModifiers recalculated(ItemStack stack,RpgGearData data) {
        var target=target(stack);
        var original=intrinsicModifiers(stack);
        var entries=new ArrayList<ItemAttributeModifiers.Entry>();
        original.modifiers().stream().filter(entry -> !owned(entry.modifier().id())).forEach(entries::add);
        double delta=effectivePower(stack,data)-nativeBasePower(stack);
        if (delta!=0) entries.add(new ItemAttributeModifiers.Entry(target.attribute,
                new AttributeModifier(modifierId(target.slot),delta,AttributeModifier.Operation.ADD_VALUE),EquipmentSlotGroup.bySlot(target.slot)));
        return new ItemAttributeModifiers(List.copyOf(entries),original.showInTooltip());
    }
}
