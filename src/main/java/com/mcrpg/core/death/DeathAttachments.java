package com.mcrpg.core.death;

import com.mcrpg.core.RpgCore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.*;

public final class DeathAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RpgCore.MOD_ID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.nbt.CompoundTag>> RECOVERY = TYPES.register("death_recovery",
            () -> AttachmentType.builder(() -> new net.minecraft.nbt.CompoundTag()).serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());
    private DeathAttachments() {}
    public static void register(IEventBus bus) { TYPES.register(bus); }
}
