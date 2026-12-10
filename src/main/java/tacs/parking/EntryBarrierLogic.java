package tacs.parking;

import java.util.List;

/**
 * Pure decision function for EntryBarrier (S1-S2: EB1, EB2, EB3, EB4, EB5, EB8, EB10).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (EntryBarrier), J1, A1, P2, P3
 */
public final class EntryBarrierLogic {

    public enum Phase {
        IDLE,
        WAIT_SPACE,
        FULL_HOLD,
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
        return switch (state.phase()) {
            case IDLE -> {
                // Implements: EB1 (Car arrives at entry -> request reservation)
                if (event instanceof Message.EntryCarDetected) {
                    State next = new State(Phase.WAIT_SPACE, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.SendToCoordinator(new Message.ReserveSpace())
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case WAIT_SPACE -> {
                // Implements: EB2 (Space granted -> display ENTER, open barrier, start barrier timer -> P3)
                if (event instanceof Message.SpaceReserved) {
                    long timerId = state.nextTimerId();
                    State next = new State(Phase.OPENING, timerId + 1L, timerId);
                    yield new DecisionResult(next, List.of(
                            new Action.EntryDisplayCmd(Action.DisplayState.ENTER),
                            new Action.EntryBarrierCmd(Action.BarrierDirection.OPEN),
                            new Action.StartBarrierTimer(timerId)
                    ));
                }
                // Implements: EB3 (Lot full -> display FULL, hold closed -> A1, P3)
                if (event instanceof Message.LotFull) {
                    State next = new State(Phase.FULL_HOLD, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.EntryDisplayCmd(Action.DisplayState.FULL)
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case FULL_HOLD -> {
                // Implements: EB4 (Rejected car backs away -> reset display to IDLE -> A1)
                if (event instanceof Message.EntryCarCleared) {
                    State next = new State(Phase.IDLE, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.EntryDisplayCmd(Action.DisplayState.IDLE)
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case OPENING -> {
                // Implements: EB5 (Barrier opened -> cancel barrier timer, start passage timer)
                if (event instanceof Message.EntryBarrierOpened) {
                    long passageTimerId = state.nextTimerId();
                    State next = new State(Phase.OPEN_WAIT_CLEAR, passageTimerId + 1L, passageTimerId);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelBarrierTimer(state.activeTimerId()),
                            new Action.StartPassageTimer(passageTimerId)
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case OPEN_WAIT_CLEAR -> {
                // Implements: EB8 (Car cleared -> cancel passage timer, close barrier, start barrier timer -> P2)
                if (event instanceof Message.EntryCarCleared) {
                    long closeTimerId = state.nextTimerId();
                    State next = new State(Phase.CLOSING, closeTimerId + 1L, closeTimerId);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelPassageTimer(state.activeTimerId()),
                            new Action.EntryBarrierCmd(Action.BarrierDirection.CLOSE),
                            new Action.StartBarrierTimer(closeTimerId)
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case CLOSING -> {
                // Implements: EB10 (Barrier closed -> cancel barrier timer, reset display to IDLE)
                if (event instanceof Message.EntryBarrierClosed) {
                    State next = new State(Phase.IDLE, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelBarrierTimer(state.activeTimerId()),
                            new Action.EntryDisplayCmd(Action.DisplayState.IDLE)
                    ));
                }
                yield new DecisionResult(state, List.of());
            }
            case STALLED, FAULT -> new DecisionResult(state, List.of());
        };
    }
}