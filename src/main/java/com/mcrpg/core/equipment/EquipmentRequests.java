package com.mcrpg.core.equipment;

import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Validates equipment requests against the current player and inventory menu.
 * The connection identifies the player. The server resolves the stack from its own slots.
 */
public final class EquipmentRequests {
    // Keep the first four wire ordinals stable. Each armor operation maps to one fixed slot.
    public enum Operation {
        EQUIP_MAIN(0,true), EQUIP_OFF(40,true), UNEQUIP_MAIN(0,false), UNEQUIP_OFF(40,false),
        EQUIP_HEAD(39,true), EQUIP_CHEST(38,true), EQUIP_LEGS(37,true), EQUIP_FEET(36,true),
        UNEQUIP_HEAD(39,false), UNEQUIP_CHEST(38,false), UNEQUIP_LEGS(37,false), UNEQUIP_FEET(36,false);
        private final int slot;
        private final boolean equip;
        Operation(int slot,boolean equip) { this.slot=slot; this.equip=equip; }
        public int source(int storage) { return equip ? storage : slot; }
        public int target(int storage) { return equip ? slot : storage; }
    }
    public enum Outcome { MOVED, INVALID_ACTOR, INACTIVE, STALE_TICKET, STALE_MENU, REFUSED }
    public record Ticket(UUID session, long revision) {}
    public record Request(UUID session, long revision, int menu, int state, Operation operation,
                          int storage, UUID item) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("rpgcore","equipment_move"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC = StreamCodec.of(
                (b,r) -> {b.writeUUID(r.session); b.writeLong(r.revision); b.writeInt(r.menu); b.writeInt(r.state);
                    b.writeEnum(r.operation); b.writeInt(r.storage); b.writeUUID(r.item);},
                b -> new Request(b.readUUID(),b.readLong(),b.readInt(),b.readInt(),
                        b.readEnum(Operation.class),b.readInt(),b.readUUID()));
        @Override public Type<? extends CustomPacketPayload> type() {return TYPE;}
    }
    // Weak actor keys: a same-UUID replacement never inherits a ticket. No inventory references/stack cache.
    private static final WeakActorState<Ticket> TICKETS = new WeakActorState<>();
    private EquipmentRequests() {}
    private static boolean current(ServerPlayer p) {
        return p != null && p.server.isSameThread() && p.isAlive() && !p.isRemoved()
                && p.server.getPlayerList().getPlayer(p.getUUID()) == p
                && p.connection != null && p.connection.player == p && p.connection.isAcceptingMessages();
    }
    /** Trusted server UI entry only. Never enables reservation or changes items. */
    public static Ticket ticket(ServerPlayer p) {
        if(!current(p) || !EquipmentReservation.active(p))return null;
        return TICKETS.computeIfAbsent(p,ignored -> new Ticket(UUID.randomUUID(),0));
    }
    static Ticket screenTicket(ServerPlayer p) {
        if(!current(p))return null;
        return TICKETS.computeIfAbsent(p,ignored->new Ticket(UUID.randomUUID(),0));
    }
    static boolean matches(ServerPlayer p,UUID session,long revision,int menu,int state) {
        var ticket=TICKETS.get(p);
        return current(p)&&ticket!=null&&ticket.session.equals(session)&&ticket.revision==revision
                &&p.containerMenu==p.inventoryMenu&&menu==p.containerMenu.containerId&&state==p.containerMenu.getStateId();
    }
    static void changed(ServerPlayer p) {
        var ticket=TICKETS.get(p);
        if(ticket!=null)TICKETS.put(p,new Ticket(ticket.session,ticket.revision+1));
    }
    public static Outcome apply(ServerPlayer p, Request r) {
        if(!current(p))return Outcome.INVALID_ACTOR;
        if(!EquipmentReservation.active(p))return Outcome.INACTIVE;
        var ticket=TICKETS.get(p);
        if(ticket==null || r==null || !ticket.session.equals(r.session) || ticket.revision!=r.revision)
            return Outcome.STALE_TICKET;
        if(p.containerMenu!=p.inventoryMenu || r.menu!=p.containerMenu.containerId
                || r.state!=p.containerMenu.getStateId())return Outcome.STALE_MENU;
        if(r.operation==null || r.item==null || r.storage<1 || r.storage>35)return Outcome.REFUSED;
        var result=switch(r.operation) {
            case EQUIP_MAIN -> EquipmentService.equipMainhand(p,r.storage,r.item);
            case EQUIP_OFF -> EquipmentService.equipOffhand(p,r.storage,r.item);
            case UNEQUIP_MAIN -> EquipmentService.unequipMainhand(p,r.storage,r.item);
            case UNEQUIP_OFF -> EquipmentService.unequipOffhand(p,r.storage,r.item);
            case EQUIP_HEAD,EQUIP_CHEST,EQUIP_LEGS,EQUIP_FEET -> EquipmentService.equipArmor(p,r.storage,r.operation.target(r.storage),r.item);
            case UNEQUIP_HEAD,UNEQUIP_CHEST,UNEQUIP_LEGS,UNEQUIP_FEET -> EquipmentService.unequipArmor(p,r.operation.source(r.storage),r.storage,r.item);
        };
        if(result!=EquipmentService.Result.MOVED)return Outcome.REFUSED;
        // EquipmentService advances the revision for all successful transfers, including direct calls.
        return Outcome.MOVED;
    }
    public static void handle(Request request, IPayloadContext context) {
        // Revalidate the actor on the server thread in case the connection changed while queued.
        var sender=context.player();
        context.enqueueWork(() -> {
            if(sender instanceof ServerPlayer player) {
                var outcome=apply(player,request);
                if(current(player))EquipmentControls.send(player,false,EquipmentMessage.outcome(outcome).key());
                if(current(player))EquipmentReservation.resync(player);
            }
        });
    }
    public static void register(IEventBus bus) {
        EquipmentControls.register(bus);
        EquipmentControl.register();
        bus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").playToServer(Request.TYPE,Request.CODEC,EquipmentRequests::handle));
    }
}
