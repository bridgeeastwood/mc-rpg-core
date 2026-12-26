package com.mcrpg.core.item;

import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator-only held-item diagnostics; no economy or player UI. */
public final class RpgItemCommands {
    private RpgItemCommands() {}
    public static void register() { NeoForge.EVENT_BUS.addListener(RpgItemCommands::onCommands); }
    private static void onCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("rpgitem").requires(source -> source.hasPermission(2));
        root.then(Commands.literal("inspect").executes(context -> inspect(context.getSource())));
        var set = Commands.literal("set_rarity");
        for (RpgRarity rarity : RpgRarity.values()) {
            set.then(Commands.literal(rarity.id()).executes(context -> {
                var player = context.getSource().getPlayerOrException();
                if (player.getMainHandItem().isEmpty()) {
                    context.getSource().sendFailure(Component.literal("Hold a nonempty item in your main hand"));
                    return 0;
                }
                RpgItemComponents.setRarity(player.getMainHandItem(), rarity);
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
                return inspect(context.getSource());
            }));
        }
        root.then(set);
        event.getDispatcher().register(root);
    }
    private static int inspect(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var stack = source.getPlayerOrException().getMainHandItem();
        if (stack.isEmpty()) {
            source.sendFailure(Component.literal("Hold a nonempty item in your main hand"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("RPG rarity authored="
                + RpgItemComponents.authoredRarity(stack).map(RpgRarity::id).orElse("absent")
                + ", effective=" + RpgItemValue.effectiveRarity(stack).id()
                + ", provisional units/item=" + RpgItemValue.provisionalUnitValue(stack)), false);
        return 1;
    }
}
