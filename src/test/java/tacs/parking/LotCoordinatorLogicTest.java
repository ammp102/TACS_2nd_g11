package tacs.parking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for LotCoordinatorLogic (LC1-LC4).
 * Verifies: LC1, LC2, LC3, LC4, J1, J2, A1, E4, P1
 */
class LotCoordinatorLogicTest {

    @Test
    void lc1ReservesSpaceWhenAvailable() {
        // Verifies: LC1, J1, P1, P3
        LotCoordinatorLogic.State initial = LotCoordinatorLogic.State.initial(2);

        LotCoordinatorLogic.DecisionResult res =
                LotCoordinatorLogic.step(initial, new Message.ReserveSpace());

        assertEquals(new LotCoordinatorLogic.State(1, 2), res.nextState());
        assertEquals(
                List.of(
                        new Action.LogEvent("SpaceCountUpdated(1)"),
                        new Action.SendToEntry(new Message.SpaceReserved())),
                res.actions());
    }

    @Test
    void lc2RejectsReserveWhenLotFull() {
        // Verifies: LC2, A1, P1, P3
        LotCoordinatorLogic.State full = new LotCoordinatorLogic.State(0, 2);

        LotCoordinatorLogic.DecisionResult res =
                LotCoordinatorLogic.step(full, new Message.ReserveSpace());

        assertEquals(full, res.nextState());
        assertEquals(
                List.of(new Action.SendToEntry(new Message.LotFull())),
                res.actions());
    }

    @Test
    void lc3ReleasesSpaceWhenBelowCapacity() {
        // Verifies: LC3, J2, E1, P1
        LotCoordinatorLogic.State state = new LotCoordinatorLogic.State(1, 2);

        LotCoordinatorLogic.DecisionResult res =
                LotCoordinatorLogic.step(state, new Message.ReleaseSpace());

        assertEquals(new LotCoordinatorLogic.State(2, 2), res.nextState());
        assertEquals(
                List.of(new Action.LogEvent("SpaceCountUpdated(2)")),
                res.actions());
    }

    @Test
    void lc4IgnoresSpuriousExitAtCapacity() {
        // Verifies: LC4, E4, P1
        LotCoordinatorLogic.State empty = LotCoordinatorLogic.State.initial(2);

        LotCoordinatorLogic.DecisionResult res =
                LotCoordinatorLogic.step(empty, new Message.ReleaseSpace());

        assertEquals(empty, res.nextState());
        assertEquals(
                List.of(new Action.LogEvent("SpuriousExitIgnored")),
                res.actions());
    }

    @Test
    void ignoresUnexpectedMessages() {
        LotCoordinatorLogic.State state = new LotCoordinatorLogic.State(1, 2);

        LotCoordinatorLogic.DecisionResult res =
                LotCoordinatorLogic.step(state, new Message.EntryCarDetected());

        assertEquals(state, res.nextState());
        assertTrue(res.actions().isEmpty());
    }

    @Test
    void rejectsOutOfBoundsState() {
        // Verifies: P1
        assertThrows(IllegalArgumentException.class, () -> new LotCoordinatorLogic.State(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> new LotCoordinatorLogic.State(3, 2));
    }
}
