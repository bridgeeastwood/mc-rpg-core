package com.mcrpg.core.progression;

import net.minecraft.nbt.NbtOps;

/** Boundary and serialization checks; run with Gradle's checkProgressionState task. */
public final class ProgressionStateCheck {
    public static void main(String[] args) {
        expectLevel(0, 1);
        expectLevel(99, 1);
        expectLevel(100, 2);
        expectLevel(299, 2);
        expectLevel(300, 3);
        expectLevel(1499, 5);
        expectLevel(1500, 6);
        if (ProgressionMath.totalXpForLevel(6) != 1500) throw new AssertionError("Level 6 threshold");
        long maxXp = Long.MAX_VALUE;
        int maxLevel = ProgressionMath.levelForTotalXp(maxXp);
        if (ProgressionMath.totalXpForLevel(maxLevel) > maxXp) throw new AssertionError("Overflow at high XP");
        ProgressionState original = new ProgressionState(ProgressionState.CURRENT_SCHEMA, 1500);
        var tag = ProgressionState.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow();
        ProgressionState decoded = ProgressionState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        if (!original.equals(decoded) || decoded.level() != 6) throw new AssertionError("NBT codec round-trip");
        expectInvalid(() -> new ProgressionState(1, -1));
        expectInvalid(() -> new ProgressionState(2, 0));
        expectInvalid(() -> ProgressionMath.levelForTotalXp(-1));
        ProgressionState awarded = ProgressionState.initial().award(99).award(1).award(1400);
        if (awarded.totalXp() != 1500 || awarded.level() != 6) throw new AssertionError("Exact award and multilevel gain");
        if (awarded.award(0).totalXp() != 1500) throw new AssertionError("Zero award");
        expectInvalid(() -> awarded.award(-1));
        expectInvalid(() -> new ProgressionState(1, Long.MAX_VALUE).award(1));
        ProgressionState claimed = awarded.awardOnce("sample:probe", 100);
        if (claimed.totalXp() != 1600 || claimed.awardOnce("sample:probe", 100) != claimed) {
            throw new AssertionError("Quest reward must be awarded once");
        }
        var claimedTag = ProgressionState.CODEC.encodeStart(NbtOps.INSTANCE, claimed).getOrThrow();
        if (!ProgressionState.CODEC.parse(NbtOps.INSTANCE, claimedTag).getOrThrow().equals(claimed)) {
            throw new AssertionError("Quest claim and XP must round-trip together");
        }
        if (!claimed.award(1).claimedRewards().contains("sample:probe")) {
            throw new AssertionError("Subsequent awards must preserve reward claims");
        }
        expectInvalid(() -> new ProgressionState(1, Long.MAX_VALUE).awardOnce("sample:overflow", 1));
        System.out.println("Progression math, awards, overflow, and NBT codec checks passed.");
    }

    private static void expectLevel(long xp, int expected) {
        int actual = ProgressionMath.levelForTotalXp(xp);
        if (actual != expected) throw new AssertionError("XP " + xp + ": expected level " + expected + ", got " + actual);
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected invalid progression value");
        } catch (IllegalArgumentException expected) {
            // Invalid persisted data must not silently become a different level.
        }
    }
}
