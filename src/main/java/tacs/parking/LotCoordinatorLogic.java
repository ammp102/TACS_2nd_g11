package tacs.parking;

import java.util.List;

/**
 * Pure decision function for LotCoordinator (LC1-LC4).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (LotCoordinator), D2
 */
public final class LotCoordinatorLogic {

    public record State(int freeSpaces, int capacity) {
        public static State initial(int capacity) {
            return new State(capacity, capacity);
        }
    }

    public record DecisionResult(State nextState, List<Action> actions) {
        public DecisionResult {
            actions = List.copyOf(actions);
        }
    }

    private LotCoordinatorLogic() {}

    public static DecisionResult step(State state, Message event) {
        // Stubbed for Red phase: returns unchanged state and no actions.
        return new DecisionResult(state, List.of());
    }
}