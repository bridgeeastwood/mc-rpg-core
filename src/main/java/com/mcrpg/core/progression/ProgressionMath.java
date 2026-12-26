package com.mcrpg.core.progression;

import java.math.BigInteger;

/** Provisional RPG XP curve. Keep all level calculations here so balancing can change independently. */
public final class ProgressionMath {
    private static final BigInteger FIFTY = BigInteger.valueOf(50);

    private ProgressionMath() {}

    /** XP to advance from level L to L+1 is 100 * L; level 1 starts at zero XP. */
    public static long totalXpForLevel(int level) {
        if (level < 1) throw new IllegalArgumentException("Level must be at least 1");
        BigInteger l = BigInteger.valueOf(level);
        return FIFTY.multiply(l.subtract(BigInteger.ONE)).multiply(l).longValueExact();
    }

    public static int levelForTotalXp(long totalXp) {
        if (totalXp < 0) throw new IllegalArgumentException("RPG XP cannot be negative");
        BigInteger xp = BigInteger.valueOf(totalXp);
        int low = 1;
        int high = Integer.MAX_VALUE;
        while (low < high) {
            int mid = low + (int) (((long) high - low + 1) / 2);
            BigInteger l = BigInteger.valueOf(mid);
            BigInteger threshold = FIFTY.multiply(l.subtract(BigInteger.ONE)).multiply(l);
            if (threshold.compareTo(xp) <= 0) low = mid;
            else high = mid - 1;
        }
        return low;
    }
}
