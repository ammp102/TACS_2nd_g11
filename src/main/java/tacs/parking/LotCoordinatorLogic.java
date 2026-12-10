package tacs.parking;

import java.util.List;

/**
 * Pure decision function for LotCoordinator (S1-S2: LC1, LC2, LC3).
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
        if (event instanceof Message.ReserveSpace) {
            // Implements: LC1 (Reserve space when available -> P1, P3)
            if (state.freeSpaces() > 0) {
                int nextFree = state.freeSpaces() - 1;
                State next = new State(nextFree, state.capacity());
                return new DecisionResult(next, List.of(
                        new Action.LogEvent("SpaceCountUpdated(" + nextFree + ")"),
                        new Action.SendToEntry(new Message.SpaceReserved())
                ));
            }
            // Implements: LC2 (Deny entry when lot is full -> A1, P1)
            return new DecisionResult(state, List.of(
                    new Action.SendToEntry(new Message.LotFull())
            ));
        }

        // Implements: LC3 (Release space after exit barrier closes -> P1)
        if (event instanceof Message.ReleaseSpace && state.freeSpaces() < state.capacity()) {
            int nextFree = state.freeSpaces() + 1;
            State next = new State(nextFree, state.capacity());
            return new DecisionResult(next, List.of(
                    new Action.LogEvent("SpaceCountUpdated(" + nextFree + ")")
            ));
        }

        return new DecisionResult(state, List.of());
    }
}