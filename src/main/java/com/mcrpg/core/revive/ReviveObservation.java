package com.mcrpg.core.revive;

/** Transient diagnostics only. Never used to answer or authorize current player state. */
final class ReviveObservation {
    private ReviveLifecycleEvent.State previous = ReviveLifecycleEvent.State.ALIVE;
    private String last = "NONE";
    private int downed;
    private int revived;
    private int deaths;

    boolean observe(ReviveLifecycleEvent.State current, boolean successfulRevive) {
        if (current == previous) return false;
        last = previous + "->" + current;
        if (current == ReviveLifecycleEvent.State.DOWNED) downed++;
        if (previous == ReviveLifecycleEvent.State.DOWNED && current == ReviveLifecycleEvent.State.ALIVE && successfulRevive) {
            revived++;
            last = "DOWNED->ALIVE/REVIVED";
        }
        if (previous == ReviveLifecycleEvent.State.DOWNED && current == ReviveLifecycleEvent.State.FULL_DEATH) deaths++;
        previous = current;
        return true;
    }

    ReviveLifecycleEvent.State previous() { return previous; }

    String summary() {
        return "last=" + last + ", enteredDowned=" + downed + ", revived=" + revived
                + ", downedFullDeaths=" + deaths;
    }
}
