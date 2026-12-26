package com.mcrpg.core.death;

import com.mcrpg.core.mixin.DeathPlayerListAccess;
import com.mcrpg.core.revive.*;
import java.util.*;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** All mutations run on the server thread; inventory and attachment share one playerdata snapshot. */
public final class DeathRecoveryService {
    private static boolean enabled;
    private DeathRecoveryService() {}
    public static void register() {
        enabled = true;
        NeoForge.EVENT_BUS.addListener(DeathRecoveryService::lifecycle);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, DeathRecoveryService::respawn);
        NeoForge.EVENT_BUS.addListener(DeathRecoveryService::login);
        NeoForge.EVENT_BUS.addListener(DeathRecoveryCommands::register);
        NeoForge.EVENT_BUS.addListener(ReclaimCommands::register);
    }
    private static void thread(ServerPlayer player) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Death recovery requires server thread");
    }
    public static DeathRecoveryState state(ServerPlayer player) {
        thread(player);
        CompoundTag raw = player.getData(DeathAttachments.RECOVERY);
        // Keep raw NBT in the attachment: an unreadable component/schema must never become an empty default.
        DeathRecoveryState decoded = raw.isEmpty() ? DeathRecoveryState.initial() : DeathRecoveryState.CODEC
                .parse(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), raw).getOrThrow();
        return decoded.bind(player.getUUID());
    }
    private static void store(ServerPlayer player, DeathRecoveryState state) {
        player.setData(DeathAttachments.RECOVERY, (CompoundTag) DeathRecoveryState.CODEC
                .encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), state).getOrThrow());
    }
    private static List<ItemStack> snapshot(ServerPlayer player) {
        var slots = new ArrayList<ItemStack>();
        for (int i = 0; i < 41; i++) slots.add(player.getInventory().getItem(i).copy());
        return slots;
    }
    /** Called ONLY inside uncancelled ServerPlayer.die, immediately before vanilla death loot. */
    public static void beforeDrops(ServerPlayer player) {
        if (!enabled) return;
        thread(player);
        DeathRecoveryState old = state(player);
        if (old.activeDeath().isPresent()) {
            // A repeated die() on the same empty corpse is harmless. Unexpected new items must not reach vanilla drops.
            if (!player.getInventory().isEmpty() || !player.containerMenu.getCarried().isEmpty()
                    || !player.inventoryMenu.getCraftSlots().isEmpty())
                throw new IllegalStateException("Unrestored death escrow plus new inventory; stop and reconcile before another death");
            return;
        }
        var transientItems = new ArrayList<ItemStack>();
        var menus = new ArrayList<AbstractContainerMenu>();
        menus.add(player.inventoryMenu);
        if (player.containerMenu != player.inventoryMenu) menus.add(player.containerMenu);
        var inputs = new ArrayList<Slot>();
        // Only vanilla player-owned crafting grids; never copy a result or external inventory slot.
        for (AbstractContainerMenu menu : menus) {
            if (!menu.getCarried().isEmpty()) transientItems.add(menu.getCarried().copy());
            int count = menu instanceof InventoryMenu ? 4 : menu instanceof CraftingMenu ? 9 : 0;
            for (int i = 1; i <= count; i++) {
                Slot slot = menu.getSlot(i);
                inputs.add(slot);
                if (slot.hasItem()) transientItems.add(slot.getItem().copy());
            }
        }
        DeathInventory.Split split = DeathInventory.split(snapshot(player), transientItems);
        DeathRecoveryState prepared = old.prepare(UUID.randomUUID(), player.level().dimension().location(), player.blockPosition(), split);
        // Validate encoding BEFORE removing a single item. Missing registries/components fail closed.
        DeathRecoveryState.CODEC.encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), prepared).getOrThrow();
        store(player, prepared);
        for (int i = 0; i < 41; i++) player.getInventory().setItem(i, ItemStack.EMPTY);
        menus.forEach(menu -> menu.setCarried(ItemStack.EMPTY));
        inputs.forEach(slot -> slot.set(ItemStack.EMPTY));
        for (AbstractContainerMenu menu : menus) {
            if (menu instanceof InventoryMenu || menu instanceof CraftingMenu) menu.getSlot(0).set(ItemStack.EMPTY);
        }
        changed(player);
        // A saved PREPARED record can be reconciled if shutdown interrupts the rest of die().
        checkpoint(player);
    }
    public static void afterDeath(ServerPlayer player) {
        if (!enabled || !player.isDeadOrDying()) return;
        DeathRecoveryState old = state(player), next = old.confirm();
        if (next == old) return;
        store(player, next);
        checkpoint(player);
    }
    private static void lifecycle(ReviveLifecycleEvent event) {
        if (event.state() == ReviveLifecycleEvent.State.FULL_DEATH) afterDeath(event.player());
    }
    private static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) reconcile(player);
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reconcile(player);
            if (!state(player).secured().isEmpty())
                player.sendSystemMessage(Component.literal("Secured escrow waiting indefinitely: /rpgreclaim status"));
            if (state(player).caches().stream().anyMatch(c -> c.status() == DeathRecoveryState.Status.AVAILABLE))
                player.sendSystemMessage(Component.literal("Private death caches waiting: /rpgcache list"));
        }
    }
    /** PREPARED only exists after uncancelled pre-drop interception; never after DOWNED entry. */
    public static void reconcile(ServerPlayer player) {
        thread(player);
        DeathRecoveryState old = state(player);
        if (old.activeDeath().isEmpty()) return;
        DeathRecoveryState confirmed = old.confirm();
        // Finish the death epoch, retaining every secured stack indefinitely for paid reclaim.
        store(player, player.isDeadOrDying() ? confirmed : confirmed.deferRestoration());
        checkpoint(player);
        if (!player.isDeadOrDying() && !confirmed.secured().isEmpty())
            player.sendSystemMessage(Component.literal("Secured loadout is safe in escrow: /rpgreclaim status, /rpgreclaim reclaim"));
    }
    private static final ReclaimPayment PAYMENT = new EmeraldReclaimPayment();
    public enum ReclaimResult { SUCCESS, NO_ESCROW, NOT_ALIVE, INSUFFICIENT_FUNDS, FULL, PERSISTENCE_FAILURE }
    public record ReclaimStatus(int stacks, long value, long available, String currency) {}
    public static ReclaimStatus reclaimStatus(ServerPlayer player) {
        var secured = state(player).secured();
        return new ReclaimStatus(secured.size(), SecuredReclaim.cost(secured), PAYMENT.available(snapshot(player)), PAYMENT.currency());
    }
    public static ReclaimResult reclaim(ServerPlayer player) {
        return reclaim(player, DeathRecoveryService::checkpoint);
    }
    /** Keep the persistence boundary explicit so a failed save can trigger rollback. */
    private static ReclaimResult reclaim(ServerPlayer player, java.util.function.Consumer<ServerPlayer> save) {
        thread(player);
        if (PlayerReviveBridge.state(player) != ReviveLifecycleEvent.State.ALIVE) return ReclaimResult.NOT_ALIVE;
        DeathRecoveryState old = state(player);
        if (old.activeDeath().isPresent()) return ReclaimResult.PERSISTENCE_FAILURE;
        if (old.secured().isEmpty()) return ReclaimResult.NO_ESCROW;
        var before = snapshot(player);
        var debit = PAYMENT.debit(before, SecuredReclaim.cost(old.secured()));
        if (debit.isEmpty()) return ReclaimResult.INSUFFICIENT_FUNDS;
        var plan = SecuredReclaim.placement(debit.get(), old.secured(), player.getInventory().getMaxStackSize());
        if (plan.isEmpty()) return ReclaimResult.FULL;
        var rawBefore = player.getData(DeathAttachments.RECOVERY).copy();
        var next = old.restored();
        var encoded = (CompoundTag) DeathRecoveryState.CODEC.encodeStart(
                player.registryAccess().createSerializationContext(NbtOps.INSTANCE), next).getOrThrow();
        // Establish a checked pre-transaction snapshot before touching payment or gear.
        try { save.accept(player); } catch (RuntimeException failure) { return ReclaimResult.PERSISTENCE_FAILURE; }
        try {
            for (int i = 0; i < 41; i++) player.getInventory().setItem(i, plan.get().get(i));
            player.setData(DeathAttachments.RECOVERY, encoded);
            save.accept(player);
        } catch (RuntimeException failure) {
            for (int i = 0; i < 41; i++) player.getInventory().setItem(i, before.get(i));
            player.setData(DeathAttachments.RECOVERY, rawBefore);
            // Roll back the checked co-save too: payment and gear always share one snapshot.
            try { save.accept(player); }
            catch (RuntimeException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
                // Disk outcome is uncertain. Stop before subsequent player actions can diverge from disk.
                com.mojang.logging.LogUtils.getLogger().error("Reclaim rollback checkpoint failed; stopping server to protect playerdata", failure);
                player.server.halt(false);
            }
            changed(player);
            return ReclaimResult.PERSISTENCE_FAILURE;
        }
        changed(player);
        return ReclaimResult.SUCCESS;
    }
    public enum RecoveryResult { SUCCESS, NOT_OWNER_OR_UNKNOWN, UNAVAILABLE, NOT_ALIVE, TOO_FAR, NO_SAFE_FALLBACK, FULL }
    public static RecoveryResult recover(ServerPlayer player, UUID id) {
        thread(player);
        if(player.isRemoved()||player.server.getPlayerList().getPlayer(player.getUUID())!=player)return RecoveryResult.NOT_ALIVE;
        DeathRecoveryState old = state(player);
        var cache = old.caches().stream().filter(c -> c.id().equals(id) && c.owner().equals(player.getUUID())).findFirst().orElse(null);
        if (cache == null) return RecoveryResult.NOT_OWNER_OR_UNKNOWN;
        if (cache.status() != DeathRecoveryState.Status.AVAILABLE) return RecoveryResult.UNAVAILABLE;
        if (PlayerReviveBridge.state(player) != ReviveLifecycleEvent.State.ALIVE || old.activeDeath().isPresent()) return RecoveryResult.NOT_ALIVE;
        GlobalPosSafe location = recoveryLocation(player.serverLevel(), cache);
        if (location == null) return RecoveryResult.NO_SAFE_FALLBACK;
        if (player.serverLevel() != location.level() || player.distanceToSqr(location.pos().getX() + .5, location.pos().getY(), location.pos().getZ() + .5) > 64)
            return RecoveryResult.TOO_FAR;
        int firstSlot=com.mcrpg.core.equipment.EquipmentReservation.active(player)?1:0;
        var plan = DeathInventory.insertion(player.getInventory().items, cache.items(), player.getInventory().getMaxStackSize(),firstSlot);
        if (plan.isEmpty()) return RecoveryResult.FULL;
        DeathRecoveryState next = old.recover(player.getUUID(), id);
        // No callbacks/Inventory.add midway: both sides replaced before a single co-save.
        for (int i = firstSlot; i < 36; i++) player.getInventory().setItem(i, plan.get().get(i));
        store(player, next);
        changed(player);
        checkpoint(player);
        return RecoveryResult.SUCCESS;
    }
    public record GlobalPosSafe(ServerLevel level, BlockPos pos) {}
    public static GlobalPosSafe recoveryLocation(ServerLevel current, DeathRecoveryState.Cache cache) {
        ServerLevel level = current.getServer().getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, cache.dimension()));
        if (level != null && standingSafe(level, cache.position())) return new GlobalPosSafe(level, cache.position());
        return fallback(current);
    }
    /** Bounded lookup, not a corpse entity or an item container. Never loads arbitrary cache chunks. */
    private static boolean standingSafe(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)) return false;
        return level.getBlockState(pos.below()).isCollisionShapeFullBlock(level, pos.below())
                && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir()
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty();
    }
    public static GlobalPosSafe fallback(ServerLevel current) {
        ServerLevel level = current.getServer().overworld();
        BlockPos origin = level.getSharedSpawnPos();
        // Spawn is server-controlled. Search loaded support blocks near it, without world edits.
        for (int radius = 0; radius <= 8; radius++) for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
            BlockPos column = origin.offset(dx, 0, dz);
            if (!level.hasChunkAt(column)) continue;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
            if (standingSafe(level, pos)) return new GlobalPosSafe(level, pos);
        }
        return null;
    }
    private static void changed(ServerPlayer player) {
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastChanges();
    }
    public static void checkpoint(ServerPlayer player) {
        // Vanilla writes temp + replaces .dat with backup. Verify because its save method logs and swallows failures.
        CompoundTag expected = player.saveWithoutId(new CompoundTag());
        ((DeathPlayerListAccess) player.server.getPlayerList()).rpgcore$save(player);
        Path file = player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
        try {
            CompoundTag actual = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            if (!actual.getCompound("neoforge:attachments").getCompound("rpgcore:death_recovery")
                    .equals(expected.getCompound("neoforge:attachments").getCompound("rpgcore:death_recovery"))
                    || !actual.getList("Inventory", Tag.TAG_COMPOUND).equals(expected.getList("Inventory", Tag.TAG_COMPOUND)))
                throw new IllegalStateException("Death transaction was not saved");
        } catch (Exception failure) {
            // Keep the conserved in-memory state; never retry an insertion or report success.
            throw new IllegalStateException("Death recovery checkpoint failed; stop server and investigate playerdata", failure);
        }
    }
}
