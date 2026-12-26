package com.mcrpg.core.client;

import com.mcrpg.core.RpgCore;
import com.mcrpg.core.progression.ProgressionAttachment;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.bus.api.SubscribeEvent;

/** Read-only local inspection of the owner's synced attachment for multiplayer testing. */
@EventBusSubscriber(modid = RpgCore.MOD_ID, value = Dist.CLIENT)
public final class ProgressionClientCommand {
    private ProgressionClientCommand() {}

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rpgxpclient").executes(context -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return 0;
            var state = player.getExistingData(ProgressionAttachment.PLAYER_PROGRESSION);
            Component message = state.map(value -> Component.literal("Client RPG level " + value.level()
                    + ", total XP " + value.totalXp()))
                    .orElseGet(() -> Component.literal("Client RPG progression has not synced yet"));
            player.displayClientMessage(message, false);
            return 1;
        }));
    }
}
