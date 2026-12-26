package com.mcrpg.core.equipment;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Owner-only equipment controls; no admin grants, target identities or client-owned stacks. */
public final class EquipmentControls {
    public enum Action { OPEN, ACTIVATE, TOGGLE }
    public record Control(Action action,UUID session,long revision,int menu,int state) implements CustomPacketPayload {
        public static final Type<Control> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("rpgcore","equipment_control"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Control> CODEC=StreamCodec.of(
                (b,p)->{b.writeEnum(p.action);b.writeUUID(p.session);b.writeLong(p.revision);b.writeInt(p.menu);b.writeInt(p.state);},
                b->new Control(b.readEnum(Action.class),b.readUUID(),b.readLong(),b.readInt(),b.readInt()));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record View(UUID session,long revision,int menu,int state,boolean active,boolean drawn,boolean open,String message)
            implements CustomPacketPayload {
        public static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("rpgcore","equipment_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf,View> CODEC=StreamCodec.of(
                (b,p)->{b.writeUUID(p.session);b.writeLong(p.revision);b.writeInt(p.menu);b.writeInt(p.state);
                    b.writeBoolean(p.active);b.writeBoolean(p.drawn);b.writeBoolean(p.open);b.writeUtf(p.message,256);},
                b->new View(b.readUUID(),b.readLong(),b.readInt(),b.readInt(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readUtf(256)));
        @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private EquipmentControls(){}
    public static void send(ServerPlayer p,boolean open,String message){
        if(!EquipmentControl.current(p))return;
        var ticket=EquipmentRequests.screenTicket(p);
        p.inventoryMenu.broadcastChanges();
        p.connection.send(new ClientboundCustomPayloadPacket(new View(ticket.session(),ticket.revision(),
                p.containerMenu.containerId,p.containerMenu.getStateId(),EquipmentReservation.active(p),
                EquipmentControl.drawn(p),open,message)));
    }
    public static void handle(Control request,IPayloadContext context){
        var sender=context.player();
        context.enqueueWork(()->{
            if(!(sender instanceof ServerPlayer p)||!EquipmentControl.current(p))return;
            if(request.action==Action.OPEN){
                if(p.containerMenu!=p.inventoryMenu||!p.inventoryMenu.getCarried().isEmpty()){
                    send(p,false,EquipmentMessage.CLOSE_MENU.key());return;
                }
                send(p,true,EquipmentMessage.OPEN.key());return;
            }
            if(!EquipmentRequests.matches(p,request.session,request.revision,request.menu,request.state)){
                send(p,false,EquipmentMessage.STALE.key());return;
            }
            String message=switch(request.action){
                case ACTIVATE->EquipmentControl.activate(p);
                case TOGGLE->EquipmentControl.toggle(p);
                default->EquipmentMessage.REFUSED.key();
            };
            send(p,false,message);
        });
    }
    public static void register(IEventBus bus){
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("1")
                .playToServer(Control.TYPE,Control.CODEC,EquipmentControls::handle)
                .playToClient(View.TYPE,View.CODEC,(p,c)->c.enqueueWork(()->
                        com.mcrpg.core.client.equipment.EquipmentClient.accept(p))));
    }
}
