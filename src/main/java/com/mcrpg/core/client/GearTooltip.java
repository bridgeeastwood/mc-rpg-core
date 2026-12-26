package com.mcrpg.core.client;
import com.mcrpg.core.item.GearInspection;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
@EventBusSubscriber(modid="rpgcore",value=Dist.CLIENT)
public final class GearTooltip {
    private GearTooltip() {}
    @SubscribeEvent public static void tooltip(ItemTooltipEvent e){e.getToolTip().addAll(GearInspection.lines(e.getItemStack()));}
}
