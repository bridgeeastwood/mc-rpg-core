package com.mcrpg.core.progression;

import net.minecraft.server.level.ServerPlayer;

/** Server-side entry point for XP awards and administrative adjustments. */
public final class ProgressionService {
    private ProgressionService() {}

    public static ProgressionState get(ServerPlayer player) {
        return player.getData(ProgressionAttachment.PLAYER_PROGRESSION);
    }

    public static ProgressionState award(ServerPlayer player, long amount) {
        ProgressionState next = get(player).award(amount);
        player.setData(ProgressionAttachment.PLAYER_PROGRESSION, next);
        return next;
    }

    /** Saves a gameplay reward claim with its XP in the same player attachment. */
    public static boolean awardOnce(ServerPlayer player, String rewardKey, long amount) {
        ProgressionState current = get(player);
        ProgressionState next = current.awardOnce(rewardKey, amount);
        if (next == current) return false;
        player.setData(ProgressionAttachment.PLAYER_PROGRESSION, next);
        return true;
    }

    /** Administrative override; gameplay rewards must use {@link #award}. */
    public static ProgressionState setForTesting(ServerPlayer player, long totalXp) {
        ProgressionState next = new ProgressionState(ProgressionState.CURRENT_SCHEMA, totalXp, get(player).claimedRewards());
        player.setData(ProgressionAttachment.PLAYER_PROGRESSION, next);
        return next;
    }
}
