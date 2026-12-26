package com.mcrpg.core.equipment;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;

/** Server-thread actor-local state. Entity.equals/hashCode use mutable native IDs reused by respawn. */
final class WeakActorState<T> {
    private static final class Key extends WeakReference<ServerPlayer> {
        private final int hash;
        Key(ServerPlayer actor,ReferenceQueue<ServerPlayer> queue){super(actor,queue);hash=System.identityHashCode(actor);}
        @Override public int hashCode(){return hash;}
        @Override public boolean equals(Object other){return this==other || other instanceof Key key && get()!=null && get()==key.get();}
    }
    private final ReferenceQueue<ServerPlayer> collected=new ReferenceQueue<>();
    private final Map<Key,T> values=new HashMap<>();
    private void release(){for(var key=collected.poll();key!=null;key=collected.poll())values.remove(key);}
    T get(ServerPlayer actor){release();return values.get(new Key(actor,null));}
    boolean containsKey(ServerPlayer actor){return get(actor)!=null;}
    void put(ServerPlayer actor,T value){release();values.put(new Key(actor,collected),Objects.requireNonNull(value));}
    T computeIfAbsent(ServerPlayer actor,Function<ServerPlayer,T> create){
        T value=get(actor);if(value==null){value=create.apply(actor);put(actor,value);}return value;
    }
}
