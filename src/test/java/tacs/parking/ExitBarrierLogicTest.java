package tacs.parking;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for ExitBarrierLogic (XB1-XB9).
 * Verifies: SPEC.md Section 5.2, XB1-XB9, J2, E2, E3, P2, P4, P5, P6
 */
class ExitBarrierLogicTest {

    @Test
    void xb1ExitCarDetectedTransitionsToOpening() {
        // Verifies: XB1, J2, P4
        ExitBarrierLogic.State initial = ExitBarrierLogic.State.initial();
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(initial, new Message.ExitCarDetected());

        assertEquals(ExitBarrierLogic.Phase.OPENING, res.nextState().phase());
        assertEquals(1L, res.nextState().activeTimerId());
        assertEquals(2L, res.nextState().nextTimerId());
        assertEquals(List.of(
                new Action.ExitBarrierCmd(Action.BarrierDirection.OPEN),
                new Action.StartBarrierTimer(1L)
        ), res.actions());
    }

    @Test
    void xb2ExitBarrierOpenedTransitionsToOpenWaitClear() {
        // Verifies: XB2, J2
        ExitBarrierLogic.State opening = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPENING, 2L, 1L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(opening, new Message.ExitBarrierOpened());

        assertEquals(ExitBarrierLogic.Phase.OPEN_WAIT_CLEAR, res.nextState().phase());
        assertEquals(2L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.CancelBarrierTimer(1L),
                new Action.StartPassageTimer(2L)
        ), res.actions());
    }

    @Test
    void xb3BarrierTimerExpiredDuringOpeningTransitionsToFault() {
        // Verifies: XB3, E2, P5
        ExitBarrierLogic.State opening = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPENING, 2L, 1L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(opening, new Message.BarrierTimerExpired(1L));

        assertEquals(ExitBarrierLogic.Phase.FAULT, res.nextState().phase());
        assertEquals(List.of(new Action.AlarmCmd(Action.AlarmState.ON)), res.actions());
    }

    @Test
    void xb4PassageTimerExpiredTransitionsToStalled() {
        // Verifies: XB4, E3, P2, P6
        ExitBarrierLogic.State waitClear = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(waitClear, new Message.PassageTimerExpired(2L));

        assertEquals(ExitBarrierLogic.Phase.STALLED, res.nextState().phase());
        assertEquals(List.of(new Action.AlarmCmd(Action.AlarmState.ON)), res.actions());
    }

    @Test
    void xb5ExitCarClearedFromWaitClearTransitionsToClosing() {
        // Verifies: XB5, J2, P2
        ExitBarrierLogic.State waitClear = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(waitClear, new Message.ExitCarCleared());

        assertEquals(ExitBarrierLogic.Phase.CLOSING, res.nextState().phase());
        assertEquals(3L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.CancelPassageTimer(2L),
                new Action.ExitBarrierCmd(Action.BarrierDirection.CLOSE),
                new Action.StartBarrierTimer(3L)
        ), res.actions());
    }

    @Test
    void xb6ExitCarClearedFromStalledTransitionsToClosing() {
        // Verifies: XB6, E3, P2
        ExitBarrierLogic.State stalled = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.STALLED, 3L, 0L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(stalled, new Message.ExitCarCleared());

        assertEquals(ExitBarrierLogic.Phase.CLOSING, res.nextState().phase());
        assertEquals(3L, res.nextState().activeTimerId());
        assertEquals(List.of(
                new Action.ExitBarrierCmd(Action.BarrierDirection.CLOSE),
                new Action.StartBarrierTimer(3L)
        ), res.actions());
    }

    @Test
    void xb7ExitBarrierClosedTransitionsToIdleAndReleasesSpace() {
        // Verifies: XB7, J2
        ExitBarrierLogic.State closing = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.CLOSING, 4L, 3L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(closing, new Message.ExitBarrierClosed());

        assertEquals(ExitBarrierLogic.Phase.IDLE, res.nextState().phase());
        assertEquals(List.of(
                new Action.CancelBarrierTimer(3L),
                new Action.SendToCoordinator(new Message.ReleaseSpace())
        ), res.actions());
    }

    @Test
    void xb8BarrierTimerExpiredDuringClosingTransitionsToFault() {
        // Verifies: XB8, E2, P5
        ExitBarrierLogic.State closing = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.CLOSING, 4L, 3L);
        ExitBarrierLogic.DecisionResult res = ExitBarrierLogic.step(closing, new Message.BarrierTimerExpired(3L));

        assertEquals(ExitBarrierLogic.Phase.FAULT, res.nextState().phase());
        assertEquals(List.of(new Action.AlarmCmd(Action.AlarmState.ON)), res.actions());
    }

    @Test
    void xb9StaleTimerAndUnexpectedEventsAreIgnored() {
        // Verifies: XB9, D1
        // Stale timer id ignored in OPENING
        ExitBarrierLogic.State opening = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPENING, 2L, 1L);
        ExitBarrierLogic.DecisionResult resStale = ExitBarrierLogic.step(opening, new Message.BarrierTimerExpired(888L));
        assertEquals(opening, resStale.nextState());
        assertTrue(resStale.actions().isEmpty());

        // Stale passage timer id ignored in OPEN_WAIT_CLEAR
        ExitBarrierLogic.State waitClear = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.OPEN_WAIT_CLEAR, 3L, 2L);
        ExitBarrierLogic.DecisionResult resStalePassage = ExitBarrierLogic.step(waitClear, new Message.PassageTimerExpired(888L));
        assertEquals(waitClear, resStalePassage.nextState());
        assertTrue(resStalePassage.actions().isEmpty());

        // Unexpected sensor in FAULT ignored
        ExitBarrierLogic.State fault = new ExitBarrierLogic.State(ExitBarrierLogic.Phase.FAULT, 5L, 0L);
        ExitBarrierLogic.DecisionResult resFault = ExitBarrierLogic.step(fault, new Message.ExitCarDetected());
        assertEquals(fault, resFault.nextState());
        assertTrue(resFault.actions().isEmpty());
    }
}
