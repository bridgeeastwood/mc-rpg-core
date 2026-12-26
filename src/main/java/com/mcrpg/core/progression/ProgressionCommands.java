package com.mcrpg.core.progression;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Read-only self inspection and permission-level-2 administrative commands. */
public final class ProgressionCommands {
    private ProgressionCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ProgressionCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rpgxp")
                .executes(context -> show(context.getSource(), context.getSource().getPlayerOrException()))
                .then(Commands.literal("inspect").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> show(context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("award").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(0))
                                        .executes(context -> award(context)))))
                .then(Commands.literal("set").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("totalXp", LongArgumentType.longArg(0))
                                        .executes(context -> set(context))))));
    }

    private static int show(CommandSourceStack source, ServerPlayer player) {
        ProgressionState state = ProgressionService.get(player);
        source.sendSuccess(() -> summary(player, state), false);
        return state.level();
    }

    private static int award(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        long amount = LongArgumentType.getLong(context, "amount");
        try {
            ProgressionState state = ProgressionService.award(player, amount);
            context.getSource().sendSuccess(() -> summary(player, state), true);
            return state.level();
        } catch (IllegalArgumentException invalid) {
            context.getSource().sendFailure(Component.literal(invalid.getMessage()));
            return 0;
        }
    }

    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        ProgressionState state = ProgressionService.setForTesting(player, LongArgumentType.getLong(context, "totalXp"));
        context.getSource().sendSuccess(() -> summary(player, state), true);
        return state.level();
    }

    private static Component summary(ServerPlayer player, ProgressionState state) {
        return Component.literal(player.getGameProfile().getName() + ": RPG level " + state.level() + ", total XP " + state.totalXp());
    }
}
