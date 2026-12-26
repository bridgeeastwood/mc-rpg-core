package com.mcrpg.core.upgrade;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import com.mcrpg.core.item.RpgGearPower;

public final class UpgradeCommands {
    private UpgradeCommands(){}
    private static String number(double value){return java.math.BigDecimal.valueOf(value).setScale(3,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
    public static void register(){NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e)->e.getDispatcher().register(Commands.literal("rpgupgrade")
        .then(Commands.literal("quote").executes(c->{
            var p=c.getSource().getPlayerOrException();try{
                var preview=UpgradeService.quote(p);var q=preview.quote();String stat=RpgGearPower.target(p.getMainHandItem()).slot()==EquipmentSlot.MAINHAND?"Damage":"Defense";
                p.sendSystemMessage(p.getMainHandItem().getHoverName().copy().append(Component.literal(" | Upgrade +"+q.currentLevel()+" -> +"+q.nextLevel()+" | Resolved "+stat+": "+number(q.currentPower())+" -> "+number(q.resultingPower())+" | Cost: "+q.coins()+" Coin + "+q.materials()+" Prototype Upgrade Material | Available: "+preview.availableCoin()+" Coin, "+preview.availableMaterials()+" materials (main inventory). Keep this exact item in this hand/slot. Confirm within 60 seconds: /rpgupgrade confirm "+preview.token())));return 1;
            }catch(IllegalArgumentException bad){p.sendSystemMessage(Component.literal("Upgrade quote rejected: "+bad.getMessage()));return 0;}
            catch(IllegalStateException bad){p.sendSystemMessage(Component.literal("Upgrade state unavailable; quote denied."));return 0;}
        }))
        .then(Commands.literal("confirm").then(Commands.argument("token",StringArgumentType.word()).executes(c->{
            var p=c.getSource().getPlayerOrException();try{
                var result=UpgradeService.confirm(p,UUID.fromString(StringArgumentType.getString(c,"token")));
                p.sendSystemMessage(Component.literal(switch(result){
                    case UPGRADED->"Upgraded exactly one gear item for the quoted Coin and materials.";
                    case STALE->"Quote expired or item/slot/session changed. Nothing consumed; request a new quote.";
                    case REPLAY->"This instance/level was already upgraded or reserved. Nothing consumed.";
                    case NOT_ALIVE->"Confirm while alive. Nothing consumed.";
                    case INSUFFICIENT_COIN->"Not enough Coin. Nothing consumed.";
                    case INSUFFICIENT_MATERIAL->"Not enough upgrade materials in main inventory. Nothing consumed.";
                }));return result==UpgradeService.Result.UPGRADED?1:0;
            }catch(IllegalArgumentException bad){p.sendSystemMessage(Component.literal("Upgrade confirmation rejected: "+bad.getMessage()));return 0;}
            catch(IllegalStateException failure){com.mojang.logging.LogUtils.getLogger().error("Checked upgrade failed for {}",p.getUUID(),failure);p.sendSystemMessage(Component.literal("Upgrade persistence unavailable; success denied. Retain this error for the operator."));return 0;}
        })))));}
}
