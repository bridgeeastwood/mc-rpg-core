package com.mcrpg.core.coin;

import com.mcrpg.core.RpgCore;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.*;

public final class CoinAttachment {
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RpgCore.MOD_ID);
    // Retain raw malformed saves too: NeoForge otherwise skips serializer exceptions and creates defaults.
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Tag>> WALLET = TYPES.register("coin_wallet",
            () -> AttachmentType.<Tag>builder(() -> CoinState.initial().toTag())
                    .serialize(new IAttachmentSerializer<Tag, Tag>() {
                        public Tag read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) { return tag.copy(); }
                        public Tag write(Tag tag, HolderLookup.Provider provider) { return tag.copy(); }
                    }).copyOnDeath().sync(new AttachmentSyncHandler<Tag>() {
                        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) { return holder == to; }
                        public void write(RegistryFriendlyByteBuf buf, Tag tag, boolean initialSync) {
                            // Pinned NeoForge 21.1.219 initial sync bypasses sendToPlayer. Explicit owner updates below.
                            if (initialSync) return;
                            var state = CoinState.fromTag(tag);
                            buf.writeVarInt(state.schemaVersion()); buf.writeLong(state.balance());
                        }
                        public Tag read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, Tag previous) {
                            return new CoinState(buf.readVarInt(), buf.readLong(), java.util.Set.of()).toTag();
                        }
                    }).build());
    private CoinAttachment() {}
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(CoinAttachment::login);
        NeoForge.EVENT_BUS.addListener(CoinAttachment::respawn);
        NeoForge.EVENT_BUS.addListener(CoinAttachment::dimension);
    }
    private static void ownerSync(ServerPlayer player) {
        try { CoinService.get(player); player.syncData(WALLET); }
        catch (IllegalArgumentException malformed) {
            com.mojang.logging.LogUtils.getLogger().error("Coin wallet unavailable for {}; retained saved data", player.getUUID(), malformed);
        }
    }
    private static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) ownerSync(p); }
    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) ownerSync(p); }
    private static void respawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) ownerSync(p); }
}
