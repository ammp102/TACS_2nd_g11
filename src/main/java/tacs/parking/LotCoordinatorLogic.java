package tacs.parking;

import java.util.List;
import java.util.Objects;

/**
 * Pure decision function for LotCoordinator (LC1-LC4).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (LotCoordinator), D2, P1
 */
public final class LotCoordinatorLogic {

    public record State(int freeSpaces, int capacity) {
        public State {
            if (capacity < 0 || freeSpaces < 0 || freeSpaces > capacity) {
                throw new IllegalArgumentException(
                        "Invalid capacity bounds: freeSpaces=" + freeSpaces + ", capacity=" + capacity);
            }
        }

        public static State initial(int capacity) {
            return new State(capacity, capacity);
        }
    }

    public record DecisionResult(State nextState, List<Action> actions) {
        public DecisionResult {
            Objects.requireNonNull(nextState, "nextState");
            actions = List.copyOf(actions);
        }
    }

    private LotCoordinatorLogic() {}

    public static DecisionResult step(State state, Message event) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(event, "event");

        if (event instanceof Message.ReserveSpace) {
            // Implements: LC1, J1, P1, P3 (Reserve space when available)
            if (state.freeSpaces() > 0) {
                State next = new State(state.freeSpaces() - 1, state.capacity());
                return new DecisionResult(next, List.of(
                        new Action.LogEvent("SpaceCountUpdated(" + next.freeSpaces() + ")"),
                        new Action.SendToEntry(new Message.SpaceReserved())
                ));
            }
            // Implements: LC2, A1, P1, P3 (Reject entry when lot is full)
            return new DecisionResult(state, List.of(
                    new Action.SendToEntry(new Message.LotFull())
            ));
        }

        if (event instanceof Message.ReleaseSpace) {
            // Implements: LC3, J2, E1, P1 (Release space when below capacity)
            if (state.freeSpaces() < state.capacity()) {
                State next = new State(state.freeSpaces() + 1, state.capacity());
                return new DecisionResult(next, List.of(
                        new Action.LogEvent("SpaceCountUpdated(" + next.freeSpaces() + ")")
                ));
            }
            // Implements: LC4, E4, P1 (Clamp at capacity and log spurious exit)
            return new DecisionResult(state, List.of(
                    new Action.LogEvent("SpuriousExitIgnored")
            ));
        }

        // Ignore unexpected messages without changing state
        return new DecisionResult(state, List.of());
    }
}
