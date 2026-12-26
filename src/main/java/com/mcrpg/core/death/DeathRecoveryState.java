package com.mcrpg.core.death;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Independent private playerdata payload. Stored stacks are never insertion buffers. */
public record DeathRecoveryState(int version, UUID owner, long revision, List<Cache> caches,
                                 Optional<UUID> activeDeath, List<Secured> secured, boolean confirmed) {
    public static final UUID UNBOUND = new UUID(0, 0);
    static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(UUID::fromString, UUID::toString);
    public enum Status { PREPARED, AVAILABLE, RECOVERED }
    public record Secured(int slot, ItemStack stack) {
        public static final Codec<Secured> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Secured::slot),
                ItemStack.CODEC.fieldOf("stack").forGetter(Secured::stack)).apply(i, Secured::new));
        public Secured {
            if (!DeathInventory.securedSlot(slot) || stack.isEmpty()) throw new IllegalArgumentException("Invalid secured entry");
            stack = stack.copy();
        }
        @Override public ItemStack stack() { return stack.copy(); }
    }
    public record Cache(UUID id, UUID owner, Status status, ResourceLocation dimension, BlockPos position,
                        List<ItemStack> items) {
        public static final Codec<Cache> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUID_CODEC.fieldOf("id").forGetter(Cache::id), UUID_CODEC.fieldOf("owner").forGetter(Cache::owner),
                Codec.STRING.xmap(Status::valueOf, Status::name).fieldOf("status").forGetter(Cache::status),
                ResourceLocation.CODEC.fieldOf("dimension").forGetter(Cache::dimension),
                BlockPos.CODEC.fieldOf("position").forGetter(Cache::position),
                ItemStack.CODEC.listOf().fieldOf("items").forGetter(Cache::items)).apply(i, Cache::new));
        public Cache {
            position = position.immutable();
            if (items.stream().anyMatch(ItemStack::isEmpty) || (status == Status.RECOVERED && !items.isEmpty()))
                throw new IllegalArgumentException("Invalid cache payload");
            items = copies(items);
        }
        @Override public List<ItemStack> items() { return copies(items); }
        public Cache available() { return new Cache(id, owner, Status.AVAILABLE, dimension, position, items); }
        public Cache recovered() { return new Cache(id, owner, Status.RECOVERED, dimension, position, List.of()); }
    }
    public static final Codec<DeathRecoveryState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("version").forGetter(DeathRecoveryState::version),
            UUID_CODEC.fieldOf("owner").forGetter(DeathRecoveryState::owner),
            Codec.LONG.fieldOf("revision").forGetter(DeathRecoveryState::revision),
            Cache.CODEC.listOf().fieldOf("caches").forGetter(DeathRecoveryState::caches),
            UUID_CODEC.optionalFieldOf("active_death").forGetter(DeathRecoveryState::activeDeath),
            Secured.CODEC.listOf().fieldOf("secured").forGetter(DeathRecoveryState::secured),
            Codec.BOOL.fieldOf("confirmed").forGetter(DeathRecoveryState::confirmed)
    ).apply(i, DeathRecoveryState::new));
    public DeathRecoveryState {
        if (version != 1 || revision < 0) throw new IllegalArgumentException("Unsupported recovery state");
        caches = List.copyOf(caches); secured = List.copyOf(secured);
        if (new HashSet<>(caches.stream().map(Cache::id).toList()).size() != caches.size()
                || caches.stream().anyMatch(c -> !c.owner().equals(owner))
                || (activeDeath.isEmpty() && confirmed)
                || caches.stream().anyMatch(c -> c.status() == Status.PREPARED && !activeDeath.filter(c.id()::equals).isPresent()))
            throw new IllegalArgumentException("Inconsistent recovery state");
    }
    public static DeathRecoveryState initial() { return new DeathRecoveryState(1, UNBOUND, 0, List.of(), Optional.empty(), List.of(), false); }
    public DeathRecoveryState bind(UUID id) {
        if (!owner.equals(UNBOUND) && !owner.equals(id)) throw new IllegalStateException("Recovery owner mismatch");
        return new DeathRecoveryState(1, id, revision, caches, activeDeath, secured, confirmed);
    }
    public DeathRecoveryState prepare(UUID id, ResourceLocation dimension, BlockPos pos, DeathInventory.Split split) {
        if (activeDeath.isPresent()) return this;
        var next = new ArrayList<>(caches);
        if (!split.unsecured().isEmpty()) next.add(new Cache(id, owner, Status.PREPARED, dimension, pos, split.unsecured()));
        var retained = new ArrayList<>(secured); retained.addAll(split.secured());
        return new DeathRecoveryState(1, owner, revision + 1, next, Optional.of(id), retained, false);
    }
    public DeathRecoveryState confirm() {
        if (activeDeath.isEmpty() || confirmed) return this;
        return new DeathRecoveryState(1, owner, revision + 1, caches.stream().map(c ->
                activeDeath.filter(c.id()::equals).isPresent() && c.status() == Status.PREPARED ? c.available() : c).toList(),
                activeDeath, secured, true);
    }
    public DeathRecoveryState deferRestoration() {
        // End this death epoch without discarding escrow. A subsequent death can preserve new secured entries too.
        return new DeathRecoveryState(1, owner, revision + 1, caches, Optional.empty(), secured, false);
    }
    public DeathRecoveryState restored() {
        if (activeDeath.isEmpty() && secured.isEmpty()) return this;
        if (activeDeath.isPresent() && !confirmed) throw new IllegalStateException("Unconfirmed death");
        return new DeathRecoveryState(1, owner, revision + 1, caches, Optional.empty(), List.of(), false);
    }
    public DeathRecoveryState recover(UUID actor, UUID id) {
        if (!owner.equals(actor)) throw new IllegalArgumentException("Wrong owner");
        Cache cache = caches.stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow();
        if (cache.status() != Status.AVAILABLE) throw new IllegalStateException("Cache unavailable or already recovered");
        return new DeathRecoveryState(1, owner, revision + 1,
                caches.stream().map(c -> c.id().equals(id) ? c.recovered() : c).toList(), activeDeath, secured, confirmed);
    }
    static List<ItemStack> copies(List<ItemStack> items) { return items.stream().map(ItemStack::copy).toList(); }
}
