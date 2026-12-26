package com.mcrpg.core.death;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class ReclaimCommands {
    private ReclaimCommands() {}
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rpgreclaim")
                .then(Commands.literal("status").executes(c -> status(c.getSource(), c.getSource().getPlayerOrException())))
                .then(Commands.literal("reclaim").executes(c -> reclaim(c.getSource().getPlayerOrException())))
                .then(Commands.literal("inspect").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c ->
                                status(c.getSource(), EntityArgument.getPlayer(c, "player"))))));
    }
    private static int status(net.minecraft.commands.CommandSourceStack source, ServerPlayer player) {
        try {
            var status = DeathRecoveryService.reclaimStatus(player);
            source.sendSuccess(() -> Component.literal(player.getGameProfile().getName() + ": "
                    + (status.stacks() == 0 ? "No secured escrow." : "Secured escrow stacks=" + status.stacks()
                    + ", provisional value=" + status.value() + ", cost=" + status.value() + " " + status.currency())
                    + "; carried funds=" + status.available() + " " + status.currency()), false);
            return 1;
        } catch (RuntimeException failure) {
            source.sendFailure(Component.literal("Secured escrow cannot be reconciled/read. Contact the operator; gear remains protected."));
            return 0;
        }
    }
    static int reclaim(ServerPlayer player) {
        DeathRecoveryService.ReclaimResult result;
        long cost = 0;
        String currency = "";
        try {
            var status = DeathRecoveryService.reclaimStatus(player);
            cost = status.value(); currency = status.currency();
            result = DeathRecoveryService.reclaim(player);
        }
        catch (RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Secured reclaim precondition failed for {}", player.getUUID(), failure);
            result = DeathRecoveryService.ReclaimResult.PERSISTENCE_FAILURE;
        }
        String message = switch (result) {
            case SUCCESS -> "Whole secured loadout reclaimed; charged " + cost + " " + currency + " once.";
            case NO_ESCROW -> "No secured escrow. No payment charged.";
            case NOT_ALIVE -> "Reclaim requires ALIVE after respawn. No payment charged.";
            case INSUFFICIENT_FUNDS -> "Insufficient carried emeralds; no payment or gear changed. Use /rpgreclaim status.";
            case FULL -> "Insufficient inventory space for the whole loadout; no payment or gear changed. Free space and retry.";
            case PERSISTENCE_FAILURE -> "Persistence/reconciliation failed. Reclaim not completed; contact the operator before continuing.";
        };
        player.sendSystemMessage(Component.literal(message));
        return result == DeathRecoveryService.ReclaimResult.SUCCESS ? 1 : 0;
    }
}
