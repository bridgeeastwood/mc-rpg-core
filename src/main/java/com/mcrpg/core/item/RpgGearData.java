package com.mcrpg.core.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** Persistent gear identity, base power and upgrade level with an optional schema 2 snapshot. */
public record RpgGearData(int schemaVersion, UUID instanceId, double basePower, int upgradeLevel, java.util.Optional<RpgGearSnapshot> snapshot) {
    public RpgGearData(int v, UUID id, double power, int level) { this(v,id,power,level,java.util.Optional.empty()); }
    public static final int CURRENT_SCHEMA = 2;
    public static final Codec<UUID> UUID_CODEC = GearIdentityCodecs.UUID_CODEC;
    public static final Codec<RpgGearData> CODEC = GearIdentityCodecs.validated(RecordCodecBuilder.create(i -> i.group(
            GearIdentityCodecs.INT.validate(v -> (v == 1 || v == CURRENT_SCHEMA) ? DataResult.success(v) : DataResult.error(() -> "Unsupported gear schema")).fieldOf("version").forGetter(RpgGearData::schemaVersion),
            UUID_CODEC.fieldOf("instance_id").forGetter(RpgGearData::instanceId),
            Codec.DOUBLE.validate(v -> Double.isFinite(v) && v >= 0 ? DataResult.success(v) : DataResult.error(() -> "Invalid gear base power")).fieldOf("base_power").forGetter(RpgGearData::basePower),
            GearIdentityCodecs.INT.validate(v -> v >= 0 && v <= 3 ? DataResult.success(v) : DataResult.error(() -> "Unsupported gear upgrade level")).fieldOf("upgrade_level").forGetter(RpgGearData::upgradeLevel),
            RpgGearSnapshot.CODEC.optionalFieldOf("snapshot").forGetter(RpgGearData::snapshot)
    ).apply(i, RpgGearData::new)));
    public static final StreamCodec<RegistryFriendlyByteBuf,RpgGearData> STREAM_CODEC = StreamCodec.of(
            (buf,data) -> { buf.writeVarInt(data.schemaVersion);buf.writeUUID(data.instanceId);buf.writeDouble(data.basePower);buf.writeVarInt(data.upgradeLevel); if(data.schemaVersion==2)buf.writeUtf(RpgGearSnapshot.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE,data.snapshot.orElseThrow()).getOrThrow().toString()); },
            buf -> { int v=buf.readVarInt();var id=buf.readUUID();double power=buf.readDouble();int level=buf.readVarInt();return new RpgGearData(v,id,power,level,v==2?java.util.Optional.of(RpgGearSnapshot.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,com.google.gson.JsonParser.parseString(buf.readUtf())).getOrThrow()):java.util.Optional.empty()); });
    public RpgGearData {
        if (schemaVersion != 1 && schemaVersion != CURRENT_SCHEMA) throw new IllegalArgumentException("Unsupported gear schema: " + schemaVersion);
        java.util.Objects.requireNonNull(snapshot);
        if ((schemaVersion==2)!=snapshot.isPresent()) throw new IllegalArgumentException("Schema/snapshot mismatch; no implicit migration");
        java.util.Objects.requireNonNull(instanceId,"Gear instance UUID is required");
        if (!Double.isFinite(basePower) || basePower < 0) throw new IllegalArgumentException("Gear base power must be finite and nonnegative");
        if (upgradeLevel < 0 || upgradeLevel > 3) throw new IllegalArgumentException("Unsupported gear upgrade level");
    }
}
