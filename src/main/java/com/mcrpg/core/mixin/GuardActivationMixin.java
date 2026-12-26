// SPDX-License-Identifier: GPL-3.0-only
// Guard activation logic based on Epic Fight 21.17.3.1, Copyright (C) 2023 Epic Fight Team.
// MC RPG Core (2026-12-26): target the packet entity instead of the observing player.
// See THIRD_PARTY.md for the upstream handler and source.

package com.mcrpg.core.mixin;

import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.network.server.SPSetSkillContainerValue;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/** Corrects Epic Fight 21.17.3.1's guard visual packet recipient (upstream issue #2572). */
@Mixin(targets = "yesman.epicfight.network.EpicFightClientBoundPayloadHandler", remap = false)
public interface GuardActivationMixin {
    @Inject(method = "handleSetSkillContainerValue", at = @At("HEAD"), cancellable = true, remap = false)
    private static void rpgcore$applyGuardToPacketEntity(
            SPSetSkillContainerValue data, IPayloadContext context, CallbackInfo callback) {
        if (data.target() != SPSetSkillContainerValue.Target.ACTIVATE
                || data.skillSlot() != SkillSlots.GUARD) {
            return;
        }

        // The upstream packet contains the correct entity ID, but the 21.17.3.1
        // client handler applies ACTIVATE to context.player() instead. That makes
        // the observer raise their own weapon and leaves the guarder idle.
        Entity guarder = context.player().level().getEntity(data.entityId());
        EpicFightCapabilities.getUnparameterizedEntityPatch(guarder, PlayerPatch.class)
                .ifPresent(patch -> {
                    SkillContainer guard = patch.getSkill(SkillSlots.GUARD);
                    if (data.boolVal()) {
                        guard.activate();
                    } else {
                        guard.deactivate();
                    }
                });
        callback.cancel();
    }
}
