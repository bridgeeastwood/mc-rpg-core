package com.mcrpg.core.death;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class DeathRecoveryCommands {
    private DeathRecoveryCommands() {}
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rpgcache")
                .then(Commands.literal("list").executes(c -> list(c.getSource().getPlayerOrException())))
                .then(Commands.literal("recover").then(Commands.argument("cache", UuidArgument.uuid()).executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    var result = DeathRecoveryService.recover(player, UuidArgument.getUuid(c, "cache"));
                    player.sendSystemMessage(Component.literal("Cache recovery: " + result));
                    if (result == DeathRecoveryService.RecoveryResult.NOT_OWNER_OR_UNKNOWN)
                        player.sendSystemMessage(Component.literal("Use /rpgcache list and click your cache to insert its exact recovery command."));
                    return result == DeathRecoveryService.RecoveryResult.SUCCESS ? 1 : 0;
                })))
                .then(Commands.literal("restore").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return ReclaimCommands.reclaim(player);
                }))
                .then(Commands.literal("inspect").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            ServerPlayer player = EntityArgument.getPlayer(c, "player");
                            var state = DeathRecoveryService.state(player);
                            c.getSource().sendSuccess(() -> Component.literal(player.getGameProfile().getName()
                                    + " owner=" + state.owner() + " revision=" + state.revision() + " active=" + state.activeDeath()
                                    + " confirmed=" + state.confirmed() + " secured=" + state.secured().size()), false);
                            for (var cache : state.caches()) c.getSource().sendSuccess(() -> Component.literal(cache.id()
                                    + " " + cache.status() + " " + cache.dimension() + " " + cache.position()
                                    + " stacks=" + cache.items().size()), false);
                            return 1;
                        }))));
    }
    private static int list(ServerPlayer player) {
        var state = DeathRecoveryService.state(player);
        int count = 0;
        for (var cache : state.caches()) {
            if (cache.status() != DeathRecoveryState.Status.AVAILABLE) continue;
            var target = DeathRecoveryService.recoveryLocation(player.serverLevel(), cache);
            player.sendSystemMessage(Component.literal(cache.id() + " stacks=" + cache.items().size() + "; recover within 8 blocks of "
                    + (target == null ? "UNAVAILABLE; contact operator" : target.level().dimension().location() + " " + target.pos()))
                    .withStyle(style -> style
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/rpgcache recover " + cache.id()))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to insert the exact recovery command")))));
            count++;
        }
        if (count == 0) player.sendSystemMessage(Component.literal("No available private death caches."));
        return count;
    }
}
