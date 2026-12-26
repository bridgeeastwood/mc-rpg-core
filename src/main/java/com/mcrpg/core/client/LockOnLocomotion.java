package com.mcrpg.core.client;

import com.mcrpg.core.RpgCore;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import yesman.epicfight.api.client.camera.EpicFightCameraAPI;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Keeps movement camera-relative while the player's facing follows Epic Fight's lock-on target. */
@EventBusSubscriber(modid = RpgCore.MOD_ID, value = Dist.CLIENT)
public final class LockOnLocomotion {
    private LockOnLocomotion() {}

    // Apply movement after Epic Fight processes input to preserve its combat controls.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.getCameraEntity() != player
                || minecraft.options.getCameraType() != CameraType.THIRD_PERSON_BACK
                || player.isPassenger() || player.isFallFlying()) {
            return;
        }

        EpicFightCameraAPI camera = EpicFightCameraAPI.getInstance();
        LivingEntity target = camera.getFocusingEntity();
        if (!camera.isLockingOnTarget() || target == null || !target.isAlive()) {
            return;
        }

        LocalPlayerPatch patch = EpicFightCapabilities.getCachedLocalPlayerPatch();
        if (patch == null || !patch.isEpicFightMode() || patch.getEntityState().turningLocked()) {
            return;
        }

        double dx = target.getX() - player.getX();
        double dz = target.getZ() - player.getZ();
        if (dx * dx + dz * dz < 1.0e-4) {
            return;
        }

        float previousYaw = player.getYRot();
        float targetYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float yawChange = Mth.wrapDegrees(targetYaw - previousYaw);
        Input input = event.getInput();
        Vec2 movement = input.getMoveVector();

        // The two camera systems have already turned keyboard input into a world movement
        // direction. Rebase that input before changing yaw, preserving its world direction.
        if (movement.lengthSquared() > 0.0F) {
            float radians = -yawChange * Mth.DEG_TO_RAD;
            float cos = Mth.cos(radians);
            float sin = Mth.sin(radians);
            input.leftImpulse = movement.x * cos - movement.y * sin;
            input.forwardImpulse = movement.x * sin + movement.y * cos;
        }
        player.setYRot(targetYaw);
    }
}
