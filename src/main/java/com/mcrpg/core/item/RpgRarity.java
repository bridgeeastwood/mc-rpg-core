package com.mcrpg.core.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Intrinsic RPG metadata. Explicit string IDs are the persistent and wire contract. */
public enum RpgRarity {
    COMMON("common"), UNCOMMON("uncommon"), RARE("rare"), EPIC("epic"), LEGENDARY("legendary");
    public static final Codec<RpgRarity> CODEC = Codec.STRING.comapFlatMap(RpgRarity::parse, RpgRarity::id);
    public static final StreamCodec<ByteBuf, RpgRarity> STREAM_CODEC = ByteBufCodecs.STRING_UTF8.map(
            id -> parse(id).getOrThrow(), RpgRarity::id);
    private final String id;
    RpgRarity(String id) { this.id = id; }
    public String id() { return id; }
    public static DataResult<RpgRarity> parse(String id) {
        for (RpgRarity rarity : values()) if (rarity.id.equals(id)) return DataResult.success(rarity);
        return DataResult.error(() -> "Unknown RPG rarity: " + id);
    }
}
