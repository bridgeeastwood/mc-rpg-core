package com.mcrpg.core.item;

import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Custody model. Only the stack count constraint is used by live gear validation. */
public final class ItemCustody {
    private ItemCustody() {}
    public enum Location { CARRIED, EQUIPMENT, WORLD_ALLOCATION, STASH, TRADE_INTENT, DEATH_CACHE, RECLAIM, CONSUMED, EXPIRED;
        public boolean terminal() { return this==CONSUMED||this==EXPIRED; }
    }
    public record State(UUID item,UUID owner,Location location,String locator,long revision) {
        public static final Codec<State> CODEC=GearIdentityCodecs.validated(RecordCodecBuilder.create(i -> i.group(
            GearIdentityCodecs.UUID_CODEC.fieldOf("item").forGetter(State::item),GearIdentityCodecs.UUID_CODEC.fieldOf("owner").forGetter(State::owner),
            RpgGearSnapshot.ids(Location.class).fieldOf("location").forGetter(State::location),Codec.STRING.fieldOf("locator").forGetter(State::locator),
            GearIdentityCodecs.LONG.fieldOf("revision").forGetter(State::revision)).apply(i,State::new)));
        public State { Objects.requireNonNull(item);Objects.requireNonNull(owner);Objects.requireNonNull(location);Objects.requireNonNull(locator);
            if(locator.isBlank()||revision<0)throw new IllegalArgumentException("Invalid custody"); }
    }
    public record Intent(UUID token,State expected,UUID destinationOwner,Location destination,String locator) {
        public static final Codec<Intent> CODEC=GearIdentityCodecs.validated(RecordCodecBuilder.create(i -> i.group(
            GearIdentityCodecs.UUID_CODEC.fieldOf("token").forGetter(Intent::token),State.CODEC.fieldOf("expected").forGetter(Intent::expected),
            GearIdentityCodecs.UUID_CODEC.fieldOf("destination_owner").forGetter(Intent::destinationOwner),
            RpgGearSnapshot.ids(Location.class).fieldOf("destination").forGetter(Intent::destination),Codec.STRING.fieldOf("locator").forGetter(Intent::locator)).apply(i,Intent::new)));
        public Intent { Objects.requireNonNull(token);Objects.requireNonNull(expected);Objects.requireNonNull(destinationOwner);Objects.requireNonNull(destination);Objects.requireNonNull(locator);
            if(expected.location.terminal()||locator.isBlank()||expected.revision==Long.MAX_VALUE)throw new IllegalArgumentException("Invalid transfer intent"); }
        public State result() { return new State(expected.item,destinationOwner,destination,locator,expected.revision+1); }
    }
    public record Receipt(Intent intent,State result) {
        public static final Codec<Receipt> CODEC=GearIdentityCodecs.validated(RecordCodecBuilder.create(i -> i.group(
            Intent.CODEC.fieldOf("intent").forGetter(Receipt::intent),State.CODEC.fieldOf("result").forGetter(Receipt::result)).apply(i,Receipt::new)));
        public Receipt { Objects.requireNonNull(intent);if(!intent.result().equals(result))throw new IllegalArgumentException("Receipt conflicts with intent"); }
    }
    public enum Reconciliation { RETRY_FROM_SOURCE, ACKNOWLEDGE_DESTINATION, CONFLICT }
    /** Never recreate an item from ambiguous evidence. Destination durable receipt precedes source acknowledgment. */
    public static Reconciliation reconcile(Intent intent,Optional<Receipt> receipt,List<State> observed) {
        if(receipt.isPresent()&&!receipt.get().intent.equals(intent))return Reconciliation.CONFLICT;
        if(observed.size()!=1)return Reconciliation.CONFLICT;
        if(receipt.isPresent())return observed.get(0).equals(intent.result())?Reconciliation.ACKNOWLEDGE_DESTINATION:Reconciliation.CONFLICT;
        return observed.get(0).equals(intent.expected)?Reconciliation.RETRY_FROM_SOURCE:Reconciliation.CONFLICT;
    }
    /** Exact request content is bound to the token. Durable receipt replay never advances a revision again. */
    public static Receipt request(Intent intent,Optional<Receipt> previous,State actual,boolean authoritative) {
        if(!authoritative)throw new IllegalArgumentException("Display copies cannot request transfer");
        if(previous.isPresent()) {
            if(!previous.get().intent.equals(intent))throw new IllegalArgumentException("Request token conflict");
            return previous.get();
        }
        return transfer(intent,actual,true);
    }
    public static Receipt transfer(Intent intent,State actual,boolean authoritative) {
        if(!authoritative||!intent.expected.equals(actual))throw new IllegalArgumentException("Display/stale/owner/location/revision conflict");
        return new Receipt(intent,intent.result());
    }
    /** A UUID is one indivisible gear item; reject duplicates even if the two locations match. */
    public static void exclusive(List<State> states) {
        var ids=new HashSet<UUID>();for(var state:states)if(!ids.add(state.item))throw new IllegalArgumentException("Duplicate authoritative custody");
    }
    public static void gearCount(int count) { if(count!=1)throw new IllegalArgumentException("Gear must have count one"); }
    /** Materials have quantities, never UUID-per-unit. No split/merge may create or lose units. */
    public static void quantities(List<Integer> before,List<Integer> after) {
        if(before.stream().anyMatch(n->n<0)||after.stream().anyMatch(n->n<0)||before.stream().mapToLong(Integer::longValue).sum()!=after.stream().mapToLong(Integer::longValue).sum())
            throw new IllegalArgumentException("Material conservation violation");
    }
}
