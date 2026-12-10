package tacs.parking;

/**
 * Side-effect actions returned by pure decision functions.
 * Implements: SPEC.md Section 5.2, 5.4, D1
 */
public sealed interface Action permits
        Action.EntryBarrierCmd,
        Action.EntryDisplayCmd,
        Action.ExitBarrierCmd,
        Action.AlarmCmd,
        Action.SendToCoordinator,
        Action.SendToEntry,
        Action.StartBarrierTimer,
        Action.CancelBarrierTimer,
        Action.StartPassageTimer,
        Action.CancelPassageTimer,
        Action.LogEvent {

    enum BarrierDirection { OPEN, CLOSE }
    enum DisplayState { IDLE, ENTER, FULL, FAULT }
    enum AlarmState { ON, OFF }

    record EntryBarrierCmd(BarrierDirection direction) implements Action {
        public String toLogString() { return "entry_barrier_cmd(" + direction + ")"; }
    }

    record EntryDisplayCmd(DisplayState state) implements Action {
        public String toLogString() { return "entry_display(" + state + ")"; }
    }

    record ExitBarrierCmd(BarrierDirection direction) implements Action {
        public String toLogString() { return "exit_barrier_cmd(" + direction + ")"; }
    }

    record AlarmCmd(AlarmState state) implements Action {
        public String toLogString() { return "alarm(" + state + ")"; }
    }

    record SendToCoordinator(Message message) implements Action {}

    record SendToEntry(Message message) implements Action {}

    record StartBarrierTimer(long timerId) implements Action {}

    record CancelBarrierTimer(long timerId) implements Action {}

    record StartPassageTimer(long timerId) implements Action {}

    record CancelPassageTimer(long timerId) implements Action {}

    record LogEvent(String text) implements Action {}
}