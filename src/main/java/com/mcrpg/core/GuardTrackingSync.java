package com.mcrpg.core;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import yesman.epicfight.network.EpicFightNetworkManager;
import yesman.epicfight.network.server.SPSetSkillContainerValue;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Keeps remote visual Guard activation aligned with the server's Guard container. */
@EventBusSubscriber(modid = RpgCore.MOD_ID)
public final class GuardTrackingSync {
    private static final Set<UUID> OBSERVED_ACTIVE_GUARDS = new HashSet<>();

    private GuardTrackingSync() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        EpicFightCapabilities.getUnparameterizedEntityPatch(player, ServerPlayerPatch.class)
                .ifPresent(patch -> {
                    UUID id = player.getUUID();
                    if (patch.getSkill(SkillSlots.GUARD).isActivated()) {
                        OBSERVED_ACTIVE_GUARDS.add(id);
                    } else if (OBSERVED_ACTIVE_GUARDS.remove(id)) {
                        // GuardSkill.cancelOnServer broadcasts this transition, but an
                        // animation-driven resetHolding (including guard break) does not.
                        // A duplicate false after ordinary release is harmless; this
                        // restores observers without changing server Guard semantics.
                        EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(
                                SPSetSkillContainerValue.activate(SkillSlots.GUARD, false, player.getId()), player);
                    }
                });
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        OBSERVED_ACTIVE_GUARDS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer observer)
                || !(event.getTarget() instanceof ServerPlayer guarder)) {
            return;
        }

        EpicFightCapabilities.getUnparameterizedEntityPatch(guarder, ServerPlayerPatch.class)
                .ifPresent(patch -> {
                    if (patch.getSkill(SkillSlots.GUARD).isActivated()) {
                        // Epic Fight's normal tracking event sends the equipped skill first.
                        EpicFightNetworkManager.sendToPlayer(
                                SPSetSkillContainerValue.activate(SkillSlots.GUARD, true, guarder.getId()),
                                observer);
                    }
                });
    }
}
