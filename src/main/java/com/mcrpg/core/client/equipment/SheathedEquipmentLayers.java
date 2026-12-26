package com.mcrpg.core.client.equipment;

import com.mcrpg.core.RpgCore;
import com.mcrpg.core.equipment.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.model.armature.HumanoidArmature;

@EventBusSubscriber(modid=RpgCore.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class SheathedEquipmentLayers {
    private SheathedEquipmentLayers() {}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(e -> {
            if (!(e.get(EntityType.PLAYER) instanceof PPlayerRenderer player))
                throw new IllegalStateException("Pinned Epic Fight player body renderer unavailable");
            // Replace this exact vanilla layer in the patched pipeline; never draw it twice.
            player.addPatchedLayer(Vanilla.class,new Patched());
        },"rpgcore:sheathed_weapon_layer");
    }
    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin:event.getSkins()) {
            PlayerRenderer renderer=event.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new Vanilla(renderer));
        }
    }
    private static boolean visible(AbstractClientPlayer player) {
        return EquipmentReservation.enabled(player) && !EquipmentControl.drawn(player)
                && !player.isInvisible() && !player.isSpectator() && player.isAlive();
    }
    private static void draw(AbstractClientPlayer player,PoseStack pose,MultiBufferSource buffers,int light,
            Consumer<SheathedWeaponPlacement.Anchor> anchor) {
        if(!visible(player))return;
        var state=EquipmentAppearance.view(player);
        state.main().ifPresent(w -> weapon(player,w,false,pose,buffers,light,anchor));
        state.off().ifPresent(w -> weapon(player,w,true,pose,buffers,light,anchor));
    }
    private static void weapon(AbstractClientPlayer player,EquipmentAppearance.Weapon weapon,boolean off,
            PoseStack pose,MultiBufferSource buffers,int light,Consumer<SheathedWeaponPlacement.Anchor> anchor) {
        var placement=SheathedWeaponPlacement.of(weapon.category(),off,player.getMainArm()==HumanoidArm.LEFT);
        pose.pushPose();
        try {
            anchor.accept(placement.anchor());
            placement.apply(pose);
            // A short-lived renderer input only. Never inserted in an inventory, attachment or request.
            var model=new ItemStack(BuiltInRegistries.ITEM.get(weapon.item()));
            if(weapon.foil())model.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
            // NONE selects the native full weapon texture, not Epic Fight's FIXED/GUI icon variant.
            Minecraft.getInstance().getItemRenderer().renderStatic(model,ItemDisplayContext.NONE,
                    light,OverlayTexture.NO_OVERLAY,pose,buffers,player.level(),player.getId());
        } finally {pose.popPose();}
    }
    public static final class Vanilla extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
        Vanilla(PlayerRenderer parent){super(parent);}
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
                float swing,float amount,float partial,float age,float yaw,float pitch) {
            draw(player,pose,buffers,light,a -> {
                getParentModel().body.translateAndRotate(pose);
                pose.translate(0,a==SheathedWeaponPlacement.Anchor.HIP?.75:.40,0);
            });
        }
    }
    public static final class Patched extends PatchedLayer<AbstractClientPlayer,AbstractClientPlayerPatch<AbstractClientPlayer>,
            PlayerModel<AbstractClientPlayer>,RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>>> {
        @Override protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch,AbstractClientPlayer player,
                RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> original,PoseStack pose,MultiBufferSource buffers,
                int light,OpenMatrix4f[] poses,float age,float yaw,float pitch,float partial) {
            if(!(patch.getArmature() instanceof HumanoidArmature body))return;
            draw(player,pose,buffers,light,a -> {
                var joint=a==SheathedWeaponPlacement.Anchor.HIP?body.torso:body.chest;
                MathUtils.mulStack(pose,poses[joint.getId()]);
                pose.scale(-1,-1,1);
            });
        }
    }
}
