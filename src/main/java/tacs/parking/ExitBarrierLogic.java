package tacs.parking;

import java.util.List;

/**
 * Pure decision function for ExitBarrier (XB1-XB9).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (ExitBarrier)
 */
public final class ExitBarrierLogic {

    public enum Phase {
        IDLE,
        OPENING,
        OPEN_WAIT_CLEAR,
        STALLED,
        CLOSING,
        FAULT
    }

    public record State(Phase phase, long nextTimerId, long activeTimerId) {
        public static State initial() {
            return new State(Phase.IDLE, 100_000L, 0L);
        }
    }

    public record DecisionResult(State nextState, List<Action> actions) {
        public DecisionResult {
            actions = List.copyOf(actions);
        }
    }

    private ExitBarrierLogic() {}

    public static DecisionResult step(State state, Message event) {
        // Stubbed for Red phase: returns unchanged state and no actions.
        return new DecisionResult(state, List.of());
    }
}