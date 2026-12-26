package com.mcrpg.core.client.equipment;

import com.mcrpg.core.item.RpgGearSnapshot.Category;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Body mount in metres. Model Y points down and Z points towards the back. */
public record SheathedWeaponPlacement(Anchor anchor, float x, float y, float z,
        float yaw, float tilt, float angle, float scale, float grip, boolean mirror) {
    public enum Anchor { HIP, BACK }
    public static SheathedWeaponPlacement of(Category category, boolean offhand, boolean leftMainArm) {
        if (!category.weapon() || offhand && category != Category.DAGGER)
            throw new IllegalArgumentException("Unsupported body mount");
        float side = leftMainArm ? -1 : 1;
        if (offhand) side = -side;
        return switch (category) {
            case LONGSWORD -> new SheathedWeaponPlacement(Anchor.HIP, .29F*side, -.14F, .02F, 90*side, 30, 225, 1.05F, -.18F, side<0);
            case DAGGER -> new SheathedWeaponPlacement(Anchor.HIP, .28F*side, -.02F, .01F, 90*side, 10, 225, .68F, -.20F, side<0);
            case GREATSWORD -> new SheathedWeaponPlacement(Anchor.BACK, -.10F*side, -.05F, .21F, side<0?180:0, 0, 215, 1.55F, 0, side<0);
            case SPEAR -> new SheathedWeaponPlacement(Anchor.BACK, .12F*side, -.30F, .21F, side<0?180:0, 0, 35, 1.85F, 0, side<0);
            default -> throw new IllegalArgumentException("Unsupported body mount");
        };
    }
    /** Caller owns push/pop. Item geometry uses Y-up, native player model uses Y-down. */
    public void apply(PoseStack pose) {
        pose.translate(x,y,z);
        // Hip blades lie in the sagittal (Y/Z) plane, not the body's broad X/Y plane.
        pose.mulPose(Axis.XP.rotationDegrees(tilt));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.scale(scale,scale,scale);
        // renderStatic/NONE centres the generated sprite. Hip mounts use the upper grip; back mounts use the sprite centre.
        // Native artwork runs lower-left grip to upper-right tip.
        pose.translate(-grip,-grip,0);
    }
}
