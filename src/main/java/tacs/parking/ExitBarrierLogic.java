package tacs.parking;

import java.util.List;

/**
 * Pure decision function for ExitBarrier (XB1-XB9).
 * No I/O, threads, locks, or clock calls allowed.
 * Implements: SPEC.md Section 5.2 (ExitBarrier), J2, E2, E3, P2, P4, P5, P6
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
        return switch (state.phase()) {
            case IDLE -> {
                // Implements: XB1 (Car arrives at exit -> open barrier, start barrier timer -> P4)
                if (event instanceof Message.ExitCarDetected) {
                    long timerId = state.nextTimerId();
                    State next = new State(Phase.OPENING, timerId + 1L, timerId);
                    yield new DecisionResult(next, List.of(
                            new Action.ExitBarrierCmd(Action.BarrierDirection.OPEN),
                            new Action.StartBarrierTimer(timerId)
                    ));
                }
                // Implements: XB9 (Ignored events)
                yield new DecisionResult(state, List.of());
            }
            case OPENING -> {
                // Implements: XB2 (Exit barrier opened -> cancel barrier timer, start passage timer)
                if (event instanceof Message.ExitBarrierOpened) {
                    long passageTimerId = state.nextTimerId();
                    State next = new State(Phase.OPEN_WAIT_CLEAR, passageTimerId + 1L, passageTimerId);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelBarrierTimer(state.activeTimerId()),
                            new Action.StartPassageTimer(passageTimerId)
                    ));
                }
                // Implements: XB3 (Exit barrier failed to open within barrier timeout -> alarm ON, FAULT -> P5)
                if (event instanceof Message.BarrierTimerExpired t && t.timerId() == state.activeTimerId()) {
                    State next = new State(Phase.FAULT, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.AlarmCmd(Action.AlarmState.ON)
                    ));
                }
                // Implements: XB9 (Ignored events)
                yield new DecisionResult(state, List.of());
            }
            case OPEN_WAIT_CLEAR -> {
                // Implements: XB4 (Vehicle stalled in exit passage -> alarm ON, hold barrier OPEN in STALLED -> P2, P6)
                if (event instanceof Message.PassageTimerExpired t && t.timerId() == state.activeTimerId()) {
                    State next = new State(Phase.STALLED, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.AlarmCmd(Action.AlarmState.ON)
                    ));
                }
                // Implements: XB5 (Car cleared exit -> cancel passage timer, close barrier, start barrier timer -> P2)
                if (event instanceof Message.ExitCarCleared) {
                    long closeTimerId = state.nextTimerId();
                    State next = new State(Phase.CLOSING, closeTimerId + 1L, closeTimerId);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelPassageTimer(state.activeTimerId()),
                            new Action.ExitBarrierCmd(Action.BarrierDirection.CLOSE),
                            new Action.StartBarrierTimer(closeTimerId)
                    ));
                }
                // Implements: XB9 (Ignored events)
                yield new DecisionResult(state, List.of());
            }
            case STALLED -> {
                // Implements: XB6 (Stalled vehicle finally cleared exit -> close barrier, start barrier timer -> P2)
                if (event instanceof Message.ExitCarCleared) {
                    long closeTimerId = state.nextTimerId();
                    State next = new State(Phase.CLOSING, closeTimerId + 1L, closeTimerId);
                    yield new DecisionResult(next, List.of(
                            new Action.ExitBarrierCmd(Action.BarrierDirection.CLOSE),
                            new Action.StartBarrierTimer(closeTimerId)
                    ));
                }
                // Implements: XB9 (Ignored events)
                yield new DecisionResult(state, List.of());
            }
            case CLOSING -> {
                // Implements: XB7 (Exit barrier closed -> cancel barrier timer, release space in coordinator)
                if (event instanceof Message.ExitBarrierClosed) {
                    State next = new State(Phase.IDLE, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.CancelBarrierTimer(state.activeTimerId()),
                            new Action.SendToCoordinator(new Message.ReleaseSpace())
                    ));
                }
                // Implements: XB8 (Exit barrier failed to close within barrier timeout -> alarm ON, FAULT -> P5)
                if (event instanceof Message.BarrierTimerExpired t && t.timerId() == state.activeTimerId()) {
                    State next = new State(Phase.FAULT, state.nextTimerId(), 0L);
                    yield new DecisionResult(next, List.of(
                            new Action.AlarmCmd(Action.AlarmState.ON)
                    ));
                }
                // Implements: XB9 (Ignored events)
                yield new DecisionResult(state, List.of());
            }
            // Implements: XB9 (Ignored events in latched FAULT state)
            case FAULT -> new DecisionResult(state, List.of());
        };
    }
}