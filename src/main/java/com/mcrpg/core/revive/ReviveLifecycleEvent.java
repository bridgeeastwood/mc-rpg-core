package com.mcrpg.core.revive;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Server-thread notification after authoritative observation; no cancellation or mutation. */
public final class ReviveLifecycleEvent extends Event {
    public enum State { ALIVE, DOWNED, FULL_DEATH }
    private final ServerPlayer player;
    private final State previous;
    private final State state;
    private final boolean revived;

    ReviveLifecycleEvent(ServerPlayer player, State previous, State state, boolean revived) {
        this.player = player;
        this.previous = previous;
        this.state = state;
        this.revived = revived;
    }

    public ServerPlayer player() { return player; }
    public State previous() { return previous; }
    public State state() { return state; }
    public boolean successfullyRevived() { return revived; }
}
