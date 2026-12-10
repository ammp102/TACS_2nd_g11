package tacs.parking;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for EntryBarrierLogic (EB1-EB12).
 * Verifies: SPEC.md Section 5.2, EB1-EB12, J1, A1, E1, E3, P2, P3, P5, P6
 */
class EntryBarrierLogicTest {

    @Test
    void eb1EntryCarDetectedTransitionsToWaitSpace() {
        // Verifies: EB1, J1
        EntryBarrierLogic.State initial = EntryBarrierLogic.State.initial();
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(initial, new Message.EntryCarDetected());

        assertEquals(EntryBarrierLogic.Phase.WAIT_SPACE, res.nextState().phase());
        assertEquals(List.of(new Action.SendToCoordinator(new Message.ReserveSpace())), res.actions());
    }

    @Test
    void eb2SpaceReservedTransitionsToOpening() {
        // Verifies: EB2, J1, P3
        EntryBarrierLogic.State waitSpace = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.WAIT_SPACE, 1L, 0L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(waitSpace, new Message.SpaceReserved());

        assertEquals(EntryBarrierLogic.Phase.OPENING, res.nextState().phase());
        assertEquals(1L, res.nextState().activeTimerId());
        assertEquals(2L, res.nextState().nextTimerId());
        assertEquals(List.of(
                new Action.EntryDisplayCmd(Action.DisplayState.ENTER),
                new Action.EntryBarrierCmd(Action.BarrierDirection.OPEN),
                new Action.StartBarrierTimer(1L)
        ), res.actions());
    }

    @Test
    void eb3LotFullTransitionsToFullHold() {
        // Verifies: EB3, A1, P3
        EntryBarrierLogic.State waitSpace = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.WAIT_SPACE, 1L, 0L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(waitSpace, new Message.LotFull());

        assertEquals(EntryBarrierLogic.Phase.FULL_HOLD, res.nextState().phase());
        assertEquals(List.of(new Action.EntryDisplayCmd(Action.DisplayState.FULL)), res.actions());
    }

    @Test
    void eb4EntryCarClearedTransitionsFromFullHoldToIdle() {
        // Verifies: EB4, A1
        EntryBarrierLogic.State fullHold = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.FULL_HOLD, 1L, 0L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(fullHold, new Message.EntryCarCleared());

        assertEquals(EntryBarrierLogic.Phase.IDLE, res.nextState().phase());
        assertEquals(List.of(new Action.EntryDisplayCmd(Action.DisplayState.IDLE)), res.actions());
    }

    @Test
    void eb5EntryBarrierOpenedTransitionsToOpenWaitClear() {
        // Verifies: EB5, J1
        EntryBarrierLogic.State opening = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPENING, 2L, 1L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(opening, new Message.EntryBarrierOpened());

        assertEquals(EntryBarrierLogic.Phase.OPEN_WAIT_CLEAR, res.nextState().phase());
        assertEquals(2L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.CancelBarrierTimer(1L),
                new Action.StartPassageTimer(2L)
        ), res.actions());
    }

    @Test
    void eb6BarrierTimerExpiredDuringOpeningTransitionsToFaultAndReleasesSpace() {
        // Verifies: EB6, E1, P5
        EntryBarrierLogic.State opening = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPENING, 2L, 1L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(opening, new Message.BarrierTimerExpired(1L));

        assertEquals(EntryBarrierLogic.Phase.FAULT, res.nextState().phase());
        assertEquals(List.of(
                new Action.AlarmCmd(Action.AlarmState.ON),
                new Action.EntryDisplayCmd(Action.DisplayState.FAULT),
                new Action.SendToCoordinator(new Message.ReleaseSpace())
        ), res.actions());
    }

    @Test
    void eb7PassageTimerExpiredTransitionsToStalled() {
        // Verifies: EB7, E3, P2, P6
        EntryBarrierLogic.State waitClear = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(waitClear, new Message.PassageTimerExpired(2L));

        assertEquals(EntryBarrierLogic.Phase.STALLED, res.nextState().phase());
        assertEquals(List.of(new Action.AlarmCmd(Action.AlarmState.ON)), res.actions());
    }

    @Test
    void eb8EntryCarClearedFromWaitClearTransitionsToClosing() {
        // Verifies: EB8, J1, P2
        EntryBarrierLogic.State waitClear = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(waitClear, new Message.EntryCarCleared());

        assertEquals(EntryBarrierLogic.Phase.CLOSING, res.nextState().phase());
        assertEquals(3L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.CancelPassageTimer(2L),
                new Action.EntryBarrierCmd(Action.BarrierDirection.CLOSE),
                new Action.StartBarrierTimer(3L)
        ), res.actions());
    }

    @Test
    void eb9EntryCarClearedFromStalledTransitionsToClosing() {
        // Verifies: EB9, E3, P2
        EntryBarrierLogic.State stalled = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.STALLED, 3L, 0L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(stalled, new Message.EntryCarCleared());

        assertEquals(EntryBarrierLogic.Phase.CLOSING, res.nextState().phase());
        assertEquals(3L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.EntryBarrierCmd(Action.BarrierDirection.CLOSE),
                new Action.StartBarrierTimer(3L)
        ), res.actions());
    }

    @Test
    void eb10EntryBarrierClosedTransitionsToIdle() {
        // Verifies: EB10, J1
        EntryBarrierLogic.State closing = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.CLOSING, 4L, 3L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(closing, new Message.EntryBarrierClosed());

        assertEquals(EntryBarrierLogic.Phase.IDLE, res.nextState().phase());
        assertEquals(List.of(
                new Action.CancelBarrierTimer(3L),
                new Action.EntryDisplayCmd(Action.DisplayState.IDLE)
        ), res.actions());
    }

    @Test
    void eb11BarrierTimerExpiredDuringClosingTransitionsToFaultWithoutSpaceRelease() {
        // Verifies: EB11, E1, P5
        EntryBarrierLogic.State closing = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.CLOSING, 4L, 3L);
        EntryBarrierLogic.DecisionResult res = EntryBarrierLogic.step(closing, new Message.BarrierTimerExpired(3L));

        assertEquals(EntryBarrierLogic.Phase.FAULT, res.nextState().phase());
        assertEquals(List.of(
                new Action.AlarmCmd(Action.AlarmState.ON),
                new Action.EntryDisplayCmd(Action.DisplayState.FAULT)
        ), res.actions());
    }

    @Test
    void eb12StaleTimerAndUnexpectedEventsAreIgnored() {
        // Verifies: EB12, D1
        // Stale timer id ignored in OPENING
        EntryBarrierLogic.State opening = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPENING, 2L, 1L);
        EntryBarrierLogic.DecisionResult resStale = EntryBarrierLogic.step(opening, new Message.BarrierTimerExpired(999L));
        assertEquals(opening, resStale.nextState());
        assertTrue(resStale.actions().isEmpty());

        // Stale passage timer id ignored in OPEN_WAIT_CLEAR
        EntryBarrierLogic.State waitClear = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        EntryBarrierLogic.DecisionResult resStalePassage = EntryBarrierLogic.step(waitClear, new Message.PassageTimerExpired(999L));
        assertEquals(waitClear, resStalePassage.nextState());
        assertTrue(resStalePassage.actions().isEmpty());

        // Unexpected sensor in FAULT ignored
        EntryBarrierLogic.State fault = new EntryBarrierLogic.State(EntryBarrierLogic.Phase.FAULT, 5L, 0L);
        EntryBarrierLogic.DecisionResult resFault = EntryBarrierLogic.step(fault, new Message.EntryCarDetected());
        assertEquals(fault, resFault.nextState());
        assertTrue(resFault.actions().isEmpty());
    }
}
