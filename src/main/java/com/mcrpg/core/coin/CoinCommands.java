package com.mcrpg.core.coin;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Permission-level-2 diagnostics only; no player-facing economy actions. */
public final class CoinCommands {
    private CoinCommands() {}
    public static void register() { NeoForge.EVENT_BUS.addListener(CoinCommands::commands); }
    private static void commands(RegisterCommandsEvent e) {
        var root = Commands.literal("rpgcoin").requires(s -> s.hasPermission(2));
        for (String action : new String[] {"inspect", "add", "spend"}) {
            var player = Commands.argument("player", EntityArgument.player());
            if (action.equals("inspect")) player.executes(c -> run(c, action));
            else player.then(Commands.argument("amount", LongArgumentType.longArg(0)).executes(c -> run(c, action)));
            root.then(Commands.literal(action).then(player));
        }
        e.getDispatcher().register(root);
    }
    private static int run(CommandContext<CommandSourceStack> c, String action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = EntityArgument.getPlayer(c, "player");
        try {
            if (action.equals("add")) CoinService.add(p, LongArgumentType.getLong(c, "amount"));
            if (action.equals("spend") && !CoinService.trySpend(p, LongArgumentType.getLong(c, "amount"))) {
                c.getSource().sendFailure(Component.literal("Insufficient Coin")); return 0;
            }
            var state = CoinService.get(p);
            c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": Coin " + state.balance()), false);
            return 1;
        } catch (IllegalArgumentException | IllegalStateException failure) {
            c.getSource().sendFailure(Component.literal(failure.getMessage())); return 0;
        }
    }
}
