package com.mcrpg.core.client;

import com.mcrpg.core.RpgCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.client.event.types.entity.ModifyPlayerLivingMotionEvent;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.skill.guard.GuardSkill;

/** Restores the Guard idle-motion listener that Epic Fight does not register for remote skills. */
@EventBusSubscriber(modid = RpgCore.MOD_ID, value = Dist.CLIENT)
public final class RemoteGuardIdleMotion {
    private RemoteGuardIdleMotion() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        EpicFightClientEventHooks.Entity.MODIFY_PLAYER_LIVING_MOTION_COMPOSITE.registerEvent(
                RemoteGuardIdleMotion::apply, "rpgcore:remote_guard_idle", -1);
    }

    private static void apply(ModifyPlayerLivingMotionEvent.CompositeLayer event) {
        var patch = event.getPlayerPatch();
        if (patch.getOriginal().isLocalPlayer()) {
            return;
        }

        SkillContainer container = patch.getSkill(SkillSlots.GUARD);
        if (container.isActivated()
                && container.getSkill() instanceof GuardSkill guard
                && guard.isHoldingWeaponAvailable(
                        patch, patch.getPrimaryItemCapability(), GuardSkill.BlockType.GUARD)) {
            event.setMotion(LivingMotions.BLOCK);
        }
    }
}
