package com.mcrpg.core.progression;

import com.mcrpg.core.RpgCore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registers persistent, server-owned progression. */
public final class ProgressionAttachment {
    private static final StreamCodec<RegistryFriendlyByteBuf, ProgressionState> NETWORK_CODEC = StreamCodec.of(
            (buffer, state) -> {
                buffer.writeVarInt(state.schemaVersion());
                buffer.writeLong(state.totalXp());
            },
            buffer -> new ProgressionState(buffer.readVarInt(), buffer.readLong()));

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RpgCore.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ProgressionState>> PLAYER_PROGRESSION =
            ATTACHMENTS.register("player_progression", () -> AttachmentType.builder(ProgressionState::initial)
                    .serialize(ProgressionState.CODEC)
                    .copyOnDeath()
                    .sync((holder, recipient) -> holder == recipient, NETWORK_CODEC)
                    .build());

    private ProgressionAttachment() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(ProgressionAttachment::onPlayerLogin);
    }

    private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Materialize the level-1 default on first join so it is included in player saves.
            player.getData(PLAYER_PROGRESSION);
        }
    }
}
