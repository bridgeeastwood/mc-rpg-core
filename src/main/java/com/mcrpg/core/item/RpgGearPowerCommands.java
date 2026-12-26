package com.mcrpg.core.item;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Permission2 technical main-hand authoring/inspection only; not loot generation or a player UI. */
public final class RpgGearPowerCommands {
    private RpgGearPowerCommands() {}
    public static void register() { NeoForge.EVENT_BUS.addListener(RpgGearPowerCommands::commands); }
    private static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("rpgpower").requires(s->s.hasPermission(2))
                .then(Commands.literal("inspect").executes(c->inspect(c.getSource())))
                .then(Commands.literal("set_base").then(Commands.argument("power",DoubleArgumentType.doubleArg(0)).executes(c->{
                    var p=c.getSource().getPlayerOrException();
                    try { RpgGearPower.author(p.getMainHandItem(),DoubleArgumentType.getDouble(c,"power"));
                        p.getInventory().setChanged();p.containerMenu.broadcastChanges();return inspect(c.getSource()); }
                    catch(IllegalArgumentException invalid) { c.getSource().sendFailure(Component.literal(invalid.getMessage()));return 0; }
                }))));
    }
    private static int inspect(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player=source.getPlayerOrException();var stack=player.getMainHandItem();
        try {
            var target=RpgGearPower.target(stack);var data=RpgGearPower.data(stack);
            source.sendSuccess(()->Component.literal("Gear "+BuiltInRegistries.ITEM.getKey(stack.getItem())
                    +"; instance="+data.map(d->d.instanceId().toString()).orElse("absent")
                    +"; rarity="+RpgItemValue.effectiveRarity(stack).id()
                    +"; resolved base power="+data.map(d->Double.toString(d.basePower())).orElse("absent")
                    +"; effective power="+data.map(d->Double.toString(RpgGearPower.effectivePower(stack,d))).orElse("absent")
                    +"; upgrade="+data.map(d->Integer.toString(d.upgradeLevel())).orElse("absent")
                    +"; slot="+target.slot().getName()+"; attribute="+BuiltInRegistries.ATTRIBUTE.getKey(target.attribute().value())
                    +"; actual item contribution="+RpgGearPower.actualItemPower(stack)
                    +"; current equipped total="+player.getAttributeValue(target.attribute())),false);return 1;
        } catch(IllegalArgumentException invalid) { source.sendFailure(Component.literal(invalid.getMessage()));return 0; }
    }
}
