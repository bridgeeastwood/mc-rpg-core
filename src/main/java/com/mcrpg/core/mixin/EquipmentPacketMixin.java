package com.mcrpg.core.mixin;
import com.mcrpg.core.equipment.EquipmentReservation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class EquipmentPacketMixin {
    @Shadow public ServerPlayer player;
    @Inject(method="handleSetCarriedItem",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handleSetCarriedItem(ServerboundSetCarriedItemPacket packet,CallbackInfo ci) {
        if(EquipmentReservation.selection(player,packet.getSlot())){EquipmentReservation.resync(player);ci.cancel();}
    }
    @Inject(method="handleContainerClick",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handleContainerClick(ServerboundContainerClickPacket packet,CallbackInfo ci) {
        if(EquipmentReservation.click(player,packet)){EquipmentReservation.resync(player);ci.cancel();}
    }
    @Inject(method="handleSetCreativeModeSlot",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handleSetCreativeModeSlot(ServerboundSetCreativeModeSlotPacket packet,CallbackInfo ci) {
        if(EquipmentReservation.creative(player,packet)){EquipmentReservation.resync(player);ci.cancel();}
    }
    @Inject(method="handlePickItem",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handlePickItem(ServerboundPickItemPacket packet,CallbackInfo ci) {
        if(EquipmentReservation.active(player)){EquipmentReservation.resync(player);ci.cancel();}
    }
    @Inject(method="handleUseItem",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handleUseItem(ServerboundUseItemPacket packet,CallbackInfo ci) {
        if(com.mcrpg.core.equipment.EquipmentControl.useDenied(player,packet.getHand())){EquipmentReservation.resync(player);ci.cancel();}
    }
    @Inject(method="handleUseItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$handleUseItemOn(ServerboundUseItemOnPacket packet,CallbackInfo ci) {
        if(com.mcrpg.core.equipment.EquipmentControl.useDenied(player,packet.getHand())){EquipmentReservation.resync(player);ci.cancel();}
    }

    @Inject(method="handleInteract",at=@At(value="INVOKE",target="Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",shift=At.Shift.AFTER),cancellable=true)
    private void equipment$interact(ServerboundInteractPacket packet,CallbackInfo ci) {
        if(!EquipmentReservation.active(player))return;
        boolean[] denied={false};
        packet.dispatch(new ServerboundInteractPacket.Handler(){
            public void onInteraction(net.minecraft.world.InteractionHand hand){
                denied[0]=com.mcrpg.core.equipment.EquipmentControl.useDenied(player,hand)
                        &&!com.mcrpg.core.equipment.EquipmentControl.reviveInteraction(player,packet.getTarget(player.serverLevel()),hand);
            }
            public void onInteraction(net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.Vec3 location){denied[0]=com.mcrpg.core.equipment.EquipmentControl.useDenied(player,hand);}
            public void onAttack(){denied[0]=!com.mcrpg.core.equipment.EquipmentControl.combat(player);}
        });
        if(denied[0]){EquipmentReservation.resync(player);ci.cancel();}
    }
}
