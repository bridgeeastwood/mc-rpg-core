package com.mcrpg.core.equipment;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.types.*;
import yesman.epicfight.network.client.CPAnimatorControl;
import yesman.epicfight.network.common.AbstractAnimatorControl.Action;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Exact mapped native motion/type checks; no client animation-name prefix authorization. */
public final class EquipmentAnimation {
    private EquipmentAnimation(){}
    public static boolean permits(ServerPlayer p,CPAnimatorControl request){
        if(!EquipmentControl.current(p)||!EquipmentControl.safe(p)||request==null||request.action()==null
                ||request.animation()==null||request.pause()||request.transitionTimeModifier()!=0
                ||request.animationVariables()==null||!request.animationVariables().isEmpty())return false;
        var pp=EpicFightCapabilities.getServerPlayerPatch(p);var animation=request.animation().get();
        if(animation==null)return false;
        var animator=(yesman.epicfight.api.animation.ServerAnimator)pp.getAnimator();
        boolean emote=animation.getClass()==EmoteAnimation.class&&request.action()==Action.PLAY
                &&request.isClientOnly()&&!request.responseToSender()&&!animator.hardPaused&&!animator.softPaused;
        if(emote)return true;
        if(request.action()!=Action.PLAY&&request.action()!=Action.PLAY_INSTANTLY)return false;
        var living=pp.getAnimator().getLivingAnimation(pp.getCurrentLivingMotion(),null);
        if(!(animation instanceof ActionAnimation)&&living!=null&&living.get()==animation)return true;
        return EquipmentControl.combat(p)&&pp.getHoldingItemCapability(InteractionHand.MAIN_HAND)
                .getAutoAttackMotion(pp).stream().anyMatch(a->a.get()==animation);
    }
}
