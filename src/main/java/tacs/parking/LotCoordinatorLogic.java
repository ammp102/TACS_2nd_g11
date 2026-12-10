package tacs.parking;

import java.util.List;

/**
 * Pure decision function for LotCoordinator (S1: LC1, LC3).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (LotCoordinator), D2, P1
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
        // Implements: LC1 (Reserve space when available -> P1, P3)
        if (event instanceof Message.ReserveSpace && state.freeSpaces() > 0) {
            State next = new State(state.freeSpaces() - 1, state.capacity());
            return new DecisionResult(next, List.of(
                    new Action.SendToEntry(new Message.SpaceReserved())
            ));
        }

        // Implements: LC3 (Release space after exit barrier closes -> P1)
        if (event instanceof Message.ReleaseSpace && state.freeSpaces() < state.capacity()) {
            State next = new State(state.freeSpaces() + 1, state.capacity());
            return new DecisionResult(next, List.of());
        }

        return new DecisionResult(state, List.of());
    }
}