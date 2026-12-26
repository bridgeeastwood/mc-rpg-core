package com.mcrpg.core.item;
import java.util.UUID;
import com.mojang.serialization.*;
final class GearIdentityCodecs {
    // Standard numeric codecs narrow Number values; never accept fractional/overflow identity metadata.
    static final Codec<Integer> INT=integral(Codec.INT,Number::intValue);
    static final Codec<Long> LONG=integral(Codec.LONG,Number::longValue);
    static <N extends Number> Codec<N> integral(Codec<N> encoder,java.util.function.Function<Number,N> convert) {
        return Codec.of(encoder,new Decoder<N>() {
            public <A> DataResult<com.mojang.datafixers.util.Pair<N,A>> decode(DynamicOps<A> ops,A input) {
                return ops.getNumberValue(input).flatMap(n -> {
                    try {
                        N value=convert.apply(n);
                        if(new java.math.BigDecimal(n.toString()).compareTo(new java.math.BigDecimal(value.toString()))!=0)
                            return DataResult.error(() -> "Nonintegral or overflowing integer metadata");
                        return DataResult.success(com.mojang.datafixers.util.Pair.of(value,ops.empty()));
                    } catch(IllegalArgumentException e) { return DataResult.error(() -> "Invalid integer metadata"); }
                });
            }
        });
    }
    static <T> Codec<T> validated(Codec<T> codec) {
        return Codec.of(codec, new Decoder<T>() {
            public <A> DataResult<com.mojang.datafixers.util.Pair<T,A>> decode(DynamicOps<A> ops,A input) {
                try { return codec.decode(ops,input); } catch(IllegalArgumentException e) { return DataResult.error(() -> e.getMessage()); }
            }
        });
    }
    public static final Codec<UUID> UUID_CODEC = Codec.STRING.comapFlatMap(value -> {
        try { var id=UUID.fromString(value); if (!id.toString().equals(value)) return DataResult.error(() -> "Noncanonical gear UUID"); return DataResult.success(id); }
        catch (IllegalArgumentException e) { return DataResult.error(() -> "Invalid gear UUID"); }
    }, UUID::toString);
}
