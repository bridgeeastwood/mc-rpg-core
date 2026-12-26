package com.mcrpg.core.economy;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Current-player main-hand quotes, followed by an explicit action-specific nonce confirmation. */
public final class EconomyCommands {
    private EconomyCommands() {}
    public static void register(){NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e)->{
        var root=Commands.literal("rpgeconomy");var quote=Commands.literal("quote");
        for(var action:EconomyQuote.Action.values())quote.then(Commands.literal(action.name().toLowerCase(java.util.Locale.ROOT)).executes(c->{
            var p=c.getSource().getPlayerOrException();try{
                var preview=EconomyService.quote(p,action);var value=preview.quote();
                p.sendSystemMessage(Component.literal(value.rarity().name()+" ").append(p.getMainHandItem().getHoverName()).append(Component.literal(" | "+action+" exactly one -> "+(action==EconomyQuote.Action.SELL?value.coins()+" Coin":value.materials()+" Prototype Upgrade Material")+". No other payout. Keep this exact item in this hand/slot. Confirm within 60 seconds: /rpgeconomy confirm "+preview.token())));
                if(action==EconomyQuote.Action.DISMANTLE)p.sendSystemMessage(Component.literal("Dismantle requires free material space before gear consumption."));return 1;
            }catch(IllegalArgumentException bad){p.sendSystemMessage(Component.literal("Quote rejected: "+bad.getMessage()));return 0;}
        }));
        root.then(quote).then(Commands.literal("confirm").then(Commands.argument("token",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrException();try{
                var result=EconomyService.confirm(p,UUID.fromString(StringArgumentType.getString(c,"token")));
                p.sendSystemMessage(Component.literal(switch(result){
                    case SOLD->"Sold exactly one gear item for the quoted Coin. No material payout.";
                    case DISMANTLED->"Dismantled exactly one gear item for the quoted material. No Coin payout.";
                    case STALE->"Quote expired or item/slot changed. Nothing consumed; request a new quote.";
                    case CONSUMED->"This instance was already consumed or reserved; no second payout.";
                    case FULL->"Not enough material capacity. Nothing consumed; free space and quote again.";
                    case NOT_ALIVE->"Confirm while alive. Nothing consumed.";
                    case OVERFLOW->"Coin balance would overflow. Nothing consumed.";
                }));return result==EconomyService.Result.SOLD||result==EconomyService.Result.DISMANTLED?1:0;
            }catch(IllegalArgumentException bad){p.sendSystemMessage(Component.literal("Confirmation rejected: "+bad.getMessage()));return 0;}
            catch(IllegalStateException failure){com.mojang.logging.LogUtils.getLogger().error("Checked economy transaction failed for {}",p.getUUID(),failure);p.sendSystemMessage(Component.literal("Economy persistence unavailable; success denied. Retain this error for the operator."));return 0;}
        })));
        e.getDispatcher().register(root);
    });}
}
