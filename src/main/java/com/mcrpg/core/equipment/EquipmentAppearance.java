package com.mcrpg.core.equipment;

import com.mcrpg.core.RpgCore;
import com.mcrpg.core.item.RpgGearSnapshot;
import com.mcrpg.core.item.RpgItemComponents;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;

/** Ephemeral server-to-client appearance, never an inventory, persisted custody or C2S authority. */
public final class EquipmentAppearance {
    public record Weapon(UUID identity, ResourceLocation item, boolean foil) {
        public Weapon {
            Objects.requireNonNull(identity);
            Objects.requireNonNull(item);
            if (category(item).isEmpty()) throw new IllegalArgumentException("Unsupported weapon appearance");
        }
        public RpgGearSnapshot.Category category() { return category(item).orElseThrow(); }
        private static Optional<RpgGearSnapshot.Category> category(ResourceLocation item) {
            return java.util.Arrays.stream(RpgGearSnapshot.Category.values())
                    .filter(c -> c.weapon() && c.accepts(item)).findFirst();
        }
    }
    public record State(Optional<Weapon> main, Optional<Weapon> off) {
        public static final State EMPTY = new State(Optional.empty(), Optional.empty());
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buf, state) -> { write(buf, state.main); write(buf, state.off); },
                buf -> new State(read(buf), read(buf)));
        public State {
            Objects.requireNonNull(main);
            Objects.requireNonNull(off);
            if (off.isPresent() && (main.isEmpty()
                    || main.get().category() != RpgGearSnapshot.Category.DAGGER
                    || off.get().category() != RpgGearSnapshot.Category.DAGGER
                    || main.get().identity.equals(off.get().identity)))
                throw new IllegalArgumentException("Invalid appearance hand topology");
        }
        private static void write(RegistryFriendlyByteBuf buf, Optional<Weapon> weapon) {
            buf.writeBoolean(weapon.isPresent());
            weapon.ifPresent(w -> { buf.writeUUID(w.identity); buf.writeResourceLocation(w.item); buf.writeBoolean(w.foil); });
        }
        private static Optional<Weapon> read(RegistryFriendlyByteBuf buf) {
            return buf.readBoolean() ? Optional.of(new Weapon(buf.readUUID(), buf.readResourceLocation(), buf.readBoolean())) : Optional.empty();
        }
    }
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RpgCore.MOD_ID);
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> VIEW =
            TYPES.register("sheathed_appearance", () -> AttachmentType.builder(() -> State.EMPTY)
                    .sync(State.CODEC).build());
    private EquipmentAppearance() {}

    /** Entity-local data follows native tracking/removal; no global UUID cache survives a lifecycle. */
    public static State view(Player player) {
        return player.hasData(VIEW) ? player.getData(VIEW) : State.EMPTY;
    }
    private static Weapon weapon(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1) throw new IllegalArgumentException("Count-one weapon required");
        var data = RpgItemComponents.canonicalData(stack).orElseThrow(() -> new IllegalArgumentException("Canonical weapon required"));
        return new Weapon(data.instanceId(), BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.hasFoil());
    }
    private static State capture(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !EquipmentReservation.active(player)
                || EquipmentControl.drawn(player)) return State.EMPTY;
        var main = player.getInventory().getItem(0);
        var off = player.getInventory().getItem(40);
        try {
            if (main.isEmpty()) return State.EMPTY;
            return new State(Optional.of(weapon(main)), off.isEmpty() ? Optional.empty() : Optional.of(weapon(off)));
        } catch (IllegalArgumentException invalid) {
            // Presentation fails closed. It never repairs/removes a malformed authoritative stack.
            return State.EMPTY;
        }
    }
    public static void refresh(ServerPlayer player) {
        if (!player.server.isSameThread() || player.server.getPlayerList().getPlayer(player.getUUID()) != player) return;
        var next = capture(player);
        if (!next.equals(view(player))) player.setData(VIEW, next);
    }
    static void register(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) refresh(player);
        });
    }
}
