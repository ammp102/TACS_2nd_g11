package tacs.parking;

/**
 * Immutable messages passed between sensors, components, and timers.
 * Implements: SPEC.md Section 5.4
 */
public sealed interface Message permits
        Message.EntryCarDetected,
        Message.EntryCarCleared,
        Message.EntryBarrierOpened,
        Message.EntryBarrierClosed,
        Message.ExitCarDetected,
        Message.ExitCarCleared,
        Message.ExitBarrierOpened,
        Message.ExitBarrierClosed,
        Message.ReserveSpace,
        Message.SpaceReserved,
        Message.LotFull,
        Message.ReleaseSpace,
        Message.BarrierTimerExpired,
        Message.PassageTimerExpired {

    String toLogString();

    record EntryCarDetected() implements Message {
        @Override public String toLogString() { return "entry_car_detected"; }
    }

    record EntryCarCleared() implements Message {
        @Override public String toLogString() { return "entry_car_cleared"; }
    }

    record EntryBarrierOpened() implements Message {
        @Override public String toLogString() { return "entry_barrier_opened"; }
    }

    record EntryBarrierClosed() implements Message {
        @Override public String toLogString() { return "entry_barrier_closed"; }
    }

    record ExitCarDetected() implements Message {
        @Override public String toLogString() { return "exit_car_detected"; }
    }

    record ExitCarCleared() implements Message {
        @Override public String toLogString() { return "exit_car_cleared"; }
    }

    record ExitBarrierOpened() implements Message {
        @Override public String toLogString() { return "exit_barrier_opened"; }
    }

    record ExitBarrierClosed() implements Message {
        @Override public String toLogString() { return "exit_barrier_closed"; }
    }

    record ReserveSpace() implements Message {
        @Override public String toLogString() { return "ReserveSpace"; }
    }

    record SpaceReserved() implements Message {
        @Override public String toLogString() { return "SpaceReserved"; }
    }

    record LotFull() implements Message {
        @Override public String toLogString() { return "LotFull"; }
    }

    record ReleaseSpace() implements Message {
        @Override public String toLogString() { return "ReleaseSpace"; }
    }

    record BarrierTimerExpired(long timerId) implements Message {
        @Override public String toLogString() { return "BarrierTimerExpired"; }
    }

    record PassageTimerExpired(long timerId) implements Message {
        @Override public String toLogString() { return "PassageTimerExpired"; }
    }
}