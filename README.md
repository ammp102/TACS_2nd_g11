# Parking Lot Controller – Embedded System (Group 11)

A Java 21 active-object embedded controller managing entry and exit for a parking lot with fixed capacity, based on pure deterministic decision functions, explicit bounded inboxes, and decoupled timing services.

## Architecture Overview

Following the active-object reference architecture:
- **Dedicated OS Threads:** Three concurrent components (`EntryBarrier`, `ExitBarrier`, `LotCoordinator`) run on separate OS threads (`new Thread(...)`). No virtual threads or thread pools.
- **Pure Decision Functions:** `EntryBarrierLogic`, `ExitBarrierLogic`, and `LotCoordinatorLogic` contain pure `(State, Event) -> (NextState, List<Action>)` transition functions without I/O, locks, or system clock calls.
- **Single Bounded Inboxes:** Components communicate only via bounded `ArrayBlockingQueue` inboxes.
- **Timer Service:** Timers are scheduled via explicit actions and self-messages with monotonically increasing IDs (`timerId`).
- **Single-Thread Ownership:** `LotCoordinator` exclusively owns and updates `free_spaces` (`0 <= free <= CAPACITY`).

## Prerequisites

- **Java 21+** (`java -version`, `javac -version`)
- **Maven 3.9+** (`mvn -v`)
- **Python 3.8+** (available in `PATH` as `python3` or `python` for `tracecheck.py`)

## Running All Checks (Single Command)

To compile the codebase, run all unit tests, execute end-to-end multi-threaded scenarios with `tracecheck`, verify temporal properties (`P1`–`P6`), and run SpotBugs static analysis:

```bash
mvn clean test
```

Expected output:
```text
[INFO] Tests run: 38, Failures: 0, Errors: 0, Skipped: 0
[INFO] BugInstance size is 0
[INFO] Error size is 0
[INFO] BUILD SUCCESS
```

## Running Individual Tests

- Run decision logic unit tests:
  ```bash
  mvn test -Dtest=EntryBarrierLogicTest,ExitBarrierLogicTest,LotCoordinatorLogicTest
  ```
- Run end-to-end scenarios:
  ```bash
  mvn test -Dtest=ScenarioTest
  ```
- Run a specific scenario test:
  ```bash
  mvn test -Dtest=ScenarioTest#testS1MainPath
  ```

## Repository Structure

```text
.
├── pom.xml                               # Build configuration, compiler flags (-Werror), SpotBugs
├── SPEC.md                               # Requirements, temporal properties (P1-P6), state machines (EB1-12, XB1-9, LC1-4)
├── TEST.md                               # Test plan, acceptance criteria, scenarios S1-S7
├── AGENTS.md                             # Context directives and constraints for AI agents
├── RETROSPECTIVE.md                      # Project retrospective and process review
├── agent_log.md                          # Log of AI agent prompts, outputs, and rejected changes
├── tracecheck/
│   └── tracecheck.py                     # Trace checker validating timed event logs against oracles
├── scenarios/                            # Timed test inputs (.input) and expected logs (.expected)
│   ├── S1_main_path.*                    # Main path: single vehicle entry and exit
│   ├── S2_lot_full_recovery.*            # Lot full rejection and recovery
│   ├── S3_stalled_vehicle.*              # Vehicle stalled under barrier (passage timeout)
│   ├── S4a_entry_open_jam.*              # Entry barrier fails to open
│   ├── S4b_entry_close_jam.*             # Entry barrier fails to close
│   ├── S4c_exit_open_jam.*               # Exit barrier fails to open
│   ├── S4d_exit_close_jam.*              # Exit barrier fails to close
│   ├── S5a_free_one.*                    # Concurrent entry/exit with 1 free space
│   ├── S5b_free_zero.*                   # Concurrent entry/exit with 0 free spaces
│   ├── S6_spurious_exit.*                # Exit attempt when lot is empty (E4, LC4)
│   └── S7_boundary_stress.*              # Rapid boundary cycling and duplicate sensor triggers
└── src/
    ├── main/java/tacs/parking/           # Controller source code
    └── test/java/tacs/parking/           # Unit tests and end-to-end scenario driver
```
