package tacs.parking;

import java.util.List;

/**
 * Pure decision function for EntryBarrier (EB1-EB12).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (EntryBarrier)
 */
public final class EntryBarrierLogic {

    public enum Phase {
        IDLE,
        WAIT_SPACE,
        OPENING,
        OPEN_WAIT_CLEAR,
        STALLED,
        CLOSING,
        FAULT
    }

    public record State(Phase phase, long nextTimerId, long activeTimerId) {
        public static State initial() {
            return new State(Phase.IDLE, 1L, 0L);
        }
    }

    public record DecisionResult(State nextState, List<Action> actions) {
        public DecisionResult {
            actions = List.copyOf(actions);
        }
    }

    private EntryBarrierLogic() {}

    public static DecisionResult step(State state, Message event) {
        // Stubbed for Red phase: returns unchanged state and no actions.
        return new DecisionResult(state, List.of());
    }
}