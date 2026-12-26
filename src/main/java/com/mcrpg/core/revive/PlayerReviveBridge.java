package com.mcrpg.core.revive;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import team.creative.playerrevive.api.IBleeding;
import team.creative.playerrevive.api.event.PlayerBleedOutEvent;
import team.creative.playerrevive.api.event.PlayerRevivedEvent;
import team.creative.playerrevive.server.PlayerReviveServer;

/** Optional pinned adapter. No saved RPG downed flag, packets, or revive mutations. */
public final class PlayerReviveBridge {
    private static final Map<UUID, ReviveObservation> OBSERVATIONS = new HashMap<>();

    private PlayerReviveBridge() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayerReviveBridge::onDeath);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::onRevived);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::onBleedOut);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerReviveBridge::onLogout);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::onTick);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::onRespawn);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::commands);
        NeoForge.EVENT_BUS.addListener(PlayerReviveBridge::onStopped);
    }

    public static boolean isDowned(ServerPlayer player) {
        return state(player) == ReviveLifecycleEvent.State.DOWNED;
    }

    /** Live server state. Death takes precedence over a not-yet-cleared attachment. */
    public static ReviveLifecycleEvent.State state(ServerPlayer player) {
        requireServerThread(player);
        if (player.isDeadOrDying()) return ReviveLifecycleEvent.State.FULL_DEATH;
        return PlayerReviveServer.getBleeding(player).isBleeding()
                ? ReviveLifecycleEvent.State.DOWNED : ReviveLifecycleEvent.State.ALIVE;
    }

    private static void requireServerThread(ServerPlayer player) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Revive bridge requires server thread");
    }

    private static void observe(ServerPlayer player, ReviveLifecycleEvent.State current, boolean revived) {
        requireServerThread(player);
        ReviveObservation history = OBSERVATIONS.computeIfAbsent(player.getUUID(), id -> new ReviveObservation());
        ReviveLifecycleEvent.State previous = history.previous();
        if (history.observe(current, revived)) {
            LogUtils.getLogger().info("[rpgrevive] {} {}: {}", player.getGameProfile().getName(), player.getUUID(), history.summary());
            NeoForge.EVENT_BUS.post(new ReviveLifecycleEvent(player, previous, current, revived));
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // PlayerRevive cancels the first lethal event and restores downed health.
        // Uncancelled death events are pre-death: confirm death after they return.
        if (event.isCanceled() && state(player) == ReviveLifecycleEvent.State.DOWNED) {
            observe(player, ReviveLifecycleEvent.State.DOWNED, false);
        }
    }

    private static void onBleedOut(PlayerBleedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && state(player) == ReviveLifecycleEvent.State.DOWNED) {
            // Event precedes setHealth(0)/die. Never publish FULL_DEATH here.
            observe(player, ReviveLifecycleEvent.State.DOWNED, false);
        }
    }

    private static void onRevived(PlayerRevivedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && state(player) == ReviveLifecycleEvent.State.ALIVE) {
            observe(player, ReviveLifecycleEvent.State.ALIVE, true);
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            observe(player, state(player), false);
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) observe(player, state(player), false);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Stock HIGHEST-priority logout handler has synchronously killed a downed player.
            observe(player, state(player), false);
            OBSERVATIONS.remove(player.getUUID());
        }
    }

    private static void onStopped(ServerStoppedEvent event) { OBSERVATIONS.clear(); }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rpgrevive").requires(source -> source.hasPermission(2))
                .then(Commands.literal("inspect").then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> {
                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                            IBleeding bleeding = PlayerReviveServer.getBleeding(player);
                            ReviveObservation history = OBSERVATIONS.get(player.getUUID());
                            String message = player.getGameProfile().getName() + " " + player.getUUID()
                                    + ": state=" + state(player) + ", bleeding=" + bleeding.isBleeding()
                                    + ", health=" + player.getHealth() + ", timeLeft=" + bleeding.timeLeft()
                                    + ", downedTime=" + bleeding.downedTime() + ", progress=" + bleeding.getProgress()
                                    + ", helpers=" + bleeding.revivingPlayers().size() + "; session "
                                    + (history == null ? "not observed yet" : history.summary());
                            context.getSource().sendSuccess(() -> Component.literal(message), false);
                            return 1;
                        }))));
    }
}
