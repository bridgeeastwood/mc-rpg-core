package com.mcrpg.core.client.equipment;

import com.mcrpg.core.equipment.*;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="rpgcore",value=Dist.CLIENT)
public final class EquipmentClient {
    private static EquipmentControls.View view;
    private static net.minecraft.client.multiplayer.ClientPacketListener connection;
    private static boolean pending;
    private static net.minecraft.client.player.LocalPlayer actor;
    private EquipmentClient(){}
    public static EquipmentControls.View view(){connection();return view;}
    private static void connection(){
        var current=Minecraft.getInstance().getConnection();
        var currentActor=Minecraft.getInstance().player;
        if(current!=connection||currentActor!=actor){connection=current;actor=currentActor;view=null;pending=false;}
    }
    public static boolean active(){
        connection();var p=Minecraft.getInstance().player;
        return p!=null&&(view!=null&&view.active()||EquipmentReservation.enabled(p));
    }
    public static boolean pending(){return pending;}
    public static void accept(EquipmentControls.View update){
        connection();
        if(view!=null&&view.session().equals(update.session())&&update.revision()<view.revision())return;
        view=update;pending=false;
        var mc=Minecraft.getInstance();
        if(update.open())mc.setScreen(new EquipmentScreen());
        else if(!(mc.screen instanceof EquipmentScreen)&&!(mc.screen instanceof EquipmentArmorScreen)&&mc.player!=null)
            mc.player.displayClientMessage(EquipmentMessage.component(update.message()),true);
    }
    public static void open(){send(EquipmentControls.Action.OPEN);}
    public static void send(EquipmentControls.Action action){
        connection();var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getConnection()==null||pending)return;
        if(action!=EquipmentControls.Action.OPEN&&view==null){open();return;}
        var session=view==null?new UUID(0,0):view.session();long revision=view==null?0:view.revision();
        pending=true;
        PacketDistributor.sendToServer(new EquipmentControls.Control(action,session,revision,
                mc.player.containerMenu.containerId,mc.player.containerMenu.getStateId()));
    }
    public static void move(EquipmentRequests.Operation operation,int storage){
        var mc=Minecraft.getInstance();var state=view();
        if(mc.player==null||state==null||!state.active()||pending)return;
        int source=operation.source(storage);
        var data=mc.player.getInventory().getItem(source).get(com.mcrpg.core.item.RpgItemComponents.GEAR_POWER);
        if(data==null)return;
        pending=true;
        PacketDistributor.sendToServer(new EquipmentRequests.Request(state.session(),state.revision(),
                mc.player.containerMenu.containerId,mc.player.containerMenu.getStateId(),operation,storage,data.instanceId()));
    }
    @SubscribeEvent public static void inventory(ScreenEvent.Init.Post event){
        if(event.getScreen() instanceof InventoryScreen screen)
            event.addListener(Button.builder(Component.translatable("screen.rpgcore.equipment.entry"),b->open())
                    .bounds(Math.max(2,screen.width/2+90),8,86,20).build());
    }
    @SubscribeEvent public static void commands(RegisterClientCommandsEvent event){
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("rpgequipment")
                .executes(c->{open();return 1;}));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        view=null;connection=null;actor=null;pending=false;
    }
    @SubscribeEvent public static void hand(RenderHandEvent event){
        var p=Minecraft.getInstance().player;
        if(p!=null&&EquipmentReservation.enabled(p)&&!EquipmentControl.drawn(p)
                &&(event.getHand()==net.minecraft.world.InteractionHand.OFF_HAND||EquipmentControl.gear(p.getMainHandItem())))
            event.setCanceled(true);
    }
}
