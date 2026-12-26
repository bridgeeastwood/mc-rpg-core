package com.mcrpg.core.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;

/** Immutable, server-owned player progression saved in a NeoForge entity attachment. */
public record ProgressionState(int schemaVersion, long totalXp, Set<String> claimedRewards) {
    public static final int CURRENT_SCHEMA = 1;
    public static final Codec<ProgressionState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("version").forGetter(ProgressionState::schemaVersion),
            Codec.LONG.fieldOf("total_xp").forGetter(ProgressionState::totalXp),
            Codec.STRING.listOf().optionalFieldOf("claimed_rewards", List.of())
                    .xmap(Set::copyOf, List::copyOf).forGetter(ProgressionState::claimedRewards)
    ).apply(instance, ProgressionState::new));

    public ProgressionState {
        if (schemaVersion != CURRENT_SCHEMA) throw new IllegalArgumentException("Unsupported progression schema: " + schemaVersion);
        if (totalXp < 0) throw new IllegalArgumentException("RPG XP cannot be negative");
        claimedRewards = Set.copyOf(claimedRewards);
    }

    public ProgressionState(int schemaVersion, long totalXp) {
        this(schemaVersion, totalXp, Set.of());
    }

    public static ProgressionState initial() {
        return new ProgressionState(CURRENT_SCHEMA, 0);
    }

    public int level() {
        return ProgressionMath.levelForTotalXp(totalXp);
    }

    public ProgressionState award(long amount) {
        if (amount < 0) throw new IllegalArgumentException("RPG XP award cannot be negative");
        try {
            return new ProgressionState(CURRENT_SCHEMA, Math.addExact(totalXp, amount), claimedRewards);
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("RPG XP award would overflow", overflow);
        }
    }

    public ProgressionState awardOnce(String rewardKey, long amount) {
        if (rewardKey == null || rewardKey.isBlank()) throw new IllegalArgumentException("Reward key is required");
        if (claimedRewards.contains(rewardKey)) return this;
        ProgressionState awarded = award(amount);
        var updatedClaims = new java.util.HashSet<>(claimedRewards);
        updatedClaims.add(rewardKey);
        return new ProgressionState(CURRENT_SCHEMA, awarded.totalXp(), updatedClaims);
    }
}
