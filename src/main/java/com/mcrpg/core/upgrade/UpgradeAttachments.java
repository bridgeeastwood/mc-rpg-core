package com.mcrpg.core.upgrade;
import com.mcrpg.core.RpgCore;
import net.minecraft.nbt.*;
import net.minecraft.core.HolderLookup;
import net.neoforged.neoforge.attachment.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.*;
/** Private per-level replay authority only: no tracking sync and no ItemStack ownership/soulbinding. */
public final class UpgradeAttachments {
    private static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,RpgCore.MOD_ID);
    public static final DeferredHolder<AttachmentType<?>,AttachmentType<Tag>> RECEIPTS=TYPES.register("upgrade_receipts",()->AttachmentType.<Tag>builder(UpgradeAttachments::initial).serialize(new IAttachmentSerializer<Tag,Tag>() {
        public Tag read(IAttachmentHolder holder,Tag tag,HolderLookup.Provider registry){return tag.copy();}
        public Tag write(Tag tag,HolderLookup.Provider registry){return tag.copy();}
    }).copyOnDeath().build());
    private static Tag initial(){return UpgradeReceipts.tag(java.util.Set.of());}
    private UpgradeAttachments() {}
    public static void register(IEventBus bus){TYPES.register(bus);}
}
