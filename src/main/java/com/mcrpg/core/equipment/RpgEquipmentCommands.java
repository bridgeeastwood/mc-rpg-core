package com.mcrpg.core.equipment;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mcrpg.core.progression.ProgressionService;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Permission-checked gear grants and a read-only held-item eligibility query. */
public final class RpgEquipmentCommands {
    private RpgEquipmentCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RpgEquipmentCommands::onCommands);
    }

    private static void onCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("rpggear").requires(source -> source.hasPermission(2));
        for (String weapon : new String[] {"longsword", "greatsword"}) {
            root.then(Commands.literal("give_" + weapon)
                    .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("minimumLevel", IntegerArgumentType.integer(1))
                                    .executes(context -> give(context.getSource(),
                                            EntityArgument.getPlayer(context, "player"), weapon,
                                            IntegerArgumentType.getInteger(context, "minimumLevel"))))));
        }
        root.then(Commands.literal("inspect")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> inspect(context.getSource(), EntityArgument.getPlayer(context, "player")))));
        event.getDispatcher().register(root);
    }

    private static int give(CommandSourceStack source, ServerPlayer player, String weapon, int level) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("epicfight", "iron_" + weapon);
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("air"))) {
            source.sendFailure(Component.literal("Pinned Epic Fight item is unavailable: " + id));
            return 0;
        }
        ItemStack stack = new ItemStack(item);
        RpgEquipment.setMinimumLevel(stack, level);
        if (!player.getInventory().add(stack)) {
            source.sendFailure(Component.literal("Target inventory has no room"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Gave " + player.getGameProfile().getName()
                + " one " + id + " with rpgcore:min_level=" + level), true);
        return 1;
    }

    private static int inspect(CommandSourceStack source, ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        var required = RpgEquipment.minimumLevel(held);
        int playerLevel = ProgressionService.get(player).level();
        boolean eligible = RpgEquipment.canUse(player, held);
        source.sendSuccess(() -> Component.literal(player.getGameProfile().getName() + " main hand "
                + BuiltInRegistries.ITEM.getKey(held.getItem()) + ": minimum RPG level "
                + (required.isPresent() ? required.getAsInt() : "absent") + ", player RPG level "
                + playerLevel + ", eligible " + eligible), false);
        return eligible ? 1 : 0;
    }
}
