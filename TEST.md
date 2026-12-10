# Parking Lot Controller – Test Plan

## 1. Acceptance Criteria ("Good Enough When")

The test suite is considered complete when all of the following criteria are met:

- **Requirements Coverage:** Scenarios cover all user journeys (`J1`, `J2`), alternative flows (`A1`–`A3`), and exception/fault flows (`E1`–`E4`) defined in `SPEC.md`.
- **State & Transition Coverage:** Every state and numbered transition in `EntryBarrier` (`EB1`–`EB12`), `ExitBarrier` (`XB1`–`XB9`), and `LotCoordinator` (`LC1`–`LC4`) is exercised by at least one scenario.
- **Temporal Property Verification:** Every property (`P1`–`P6`) is challenged by at least one scenario and checked against the event log via `tracecheck` using the named timing constants (`ENTRY_DECISION_LIMIT`, `EXIT_OPEN_LIMIT`, `BARRIER_TIMEOUT`, `PASSAGE_TIMEOUT`, `ALARM_LIMIT`).
- **Concurrency Confidence:** Scenarios involving concurrent entry and exit (`A2`) are run multiple times to expose scheduling interleavings without violating `P1` or `P2`.
- **Design Conformance:** Each component's decision function is reviewed line-by-line against its state diagram in `SPEC.md` Section 5.2, including verifying that out-of-state events (`EB12`, `XB9`) are ignored.
- **Automated Quality Gate:** Running `mvn test` executes all scenario tests and static analysis (SpotBugs / Error Prone) with zero failures and zero warnings.
- **Regression Preservation:** Any unexpected failure discovered during development or stress testing is minimized and kept as a regression scenario.

---

## 2. Ordered Scenarios (`S1`–`S7`)

Scenarios are ordered for test-first incremental implementation (`CAPACITY = 2`, initial `free_spaces = 2`).

| ID | Scenario | Requirements & Properties Verified | Summary of Events & Expected Outcome | Transitions Added |
| :--- | :--- | :--- | :--- | :--- |
| **S1** | Main Path: Single Entry & Exit | `J1`, `J2`, `P1`, `P2`, `P3`, `P4` | Car 1 enters (`free_spaces`: 2 → 1), barrier opens, car clears, barrier closes. Car 1 then exits, barrier opens, car clears, barrier closes (`free_spaces`: 1 → 2). Full expected log. | `EB1`, `EB2`, `EB5`, `EB8`, `EB10`, `LC1`, `XB1`, `XB2`, `XB5`, `XB7`, `LC3` |
| **S2** | Lot Full & Space Freed Recovery | `A1`, `A3`, `P1`, `P2`, `P3` | Two cars enter (`free_spaces`: 2 → 1 → 0). Car 3 arrives at entry, sees `entry_display(FULL)` within `ENTRY_DECISION_LIMIT` while barrier stays closed, then backs off (`entry_car_cleared` → `IDLE`). One car exits (`free_spaces`: 0 → 1). Car 3 retries and enters (`free_spaces`: 1 → 0). | `EB3`, `EB4`, `LC2` |
| **S3** | Stalled Vehicle Under Barrier | `E3`, `P2`, `P6` | Car enters and barrier confirms `OPENED`, but `entry_car_cleared` does not arrive within `PASSAGE_TIMEOUT`. Controller emits `alarm(ON)` within `PASSAGE_TIMEOUT + ALARM_LIMIT` and does **not** send `CLOSE`. Car later clears, and barrier closes normally. Repeat for exit lane. | `EB7`, `EB9`, `XB4`, `XB6` |
| **S4** | Barrier Jams (Entry & Exit) | `E1`, `E2`, `P1`, `P5` | **Part A (Entry open jam):** Car arrives, space reserved (`2 → 1`), `entry_barrier_cmd(OPEN)` sent, no `entry_barrier_opened` within `BARRIER_TIMEOUT` → `alarm(ON)` within `BARRIER_TIMEOUT + ALARM_LIMIT`, `entry_display(FAULT)`, space released (`1 → 2`), `FAULT` state. **Part B (Entry close jam):** Car enters and clears, `entry_barrier_cmd(CLOSE)` sent, no `entry_barrier_closed` → `alarm(ON)`, `entry_display(FAULT)`, space stays reserved. **Part C (Exit open & close jams):** Missing `exit_barrier_opened` and missing `exit_barrier_closed` each trigger `alarm(ON)` and `FAULT`. | `EB6`, `EB11`, `XB3`, `XB8` |
| **S5** | Concurrent Entry & Exit | `A2`, `P1`, `P2`, `P3`, `P4` | Lot starts at 1 free space (and a variant at 0 free spaces). Vehicles trigger `entry_car_detected` and `exit_car_detected` simultaneously. Both barriers run on separate OS threads while `LotCoordinator` processes requests sequentially. Run multiple times; `0 <= free <= 2` holds in every run. | Concurrent interleavings of `LC1`, `LC2`, `LC3` |
| **S6** | Spurious Exit on Empty Lot | `E4`, `P1` | With lot empty (`free_spaces == 2`), an exit sequence completes. `LotCoordinator` logs `SpuriousExitIgnored` and keeps `free_spaces == 2` (never increments to 3). | `LC4` |
| **S7** | Boundary Stress & Rapid Cycles | `J1`, `J2`, `A1`, `A2`, `P1`–`P4` | Back-to-back arrivals and exits cycling across `0` and `CAPACITY` with overlapping entry/exit operations and duplicate sensor triggers. Executed across repeated runs to verify no deadlocks, dropped messages, or stale timer misfires. | `EB12`, `XB9` (plus repeated cycles of `EB1`–`EB10`, `XB1`–`XB7`, `LC1`–`LC3`) |

---

## 3. How the Tests Are Built (Java 21+)

- **Architecture Alignment:** Follows `SPEC.md` Section 5.1 using three OS threads (`Thread`—no virtual threads or async tasks) for `EntryBarrier`, `ExitBarrier`, and `LotCoordinator`, each reading from a single bounded `ArrayBlockingQueue`.
- **Test Harness & Fake Hardware:** A JUnit 5 test runner spawns fake hardware threads that simulate barrier motors, limit switches, and presence sensors through queues, plus a scenario driver that injects timed inputs and fault hooks (such as suppressing `*_barrier_opened` for `S4`).
- **Event Log & Oracle Checking:** Every inter-component message and actuator/sensor event is written with a timestamp to the event log. After each scenario run, `tracecheck` compares the actual log against the scenario's expected log (written from `SPEC.md` without inspecting controller code).
- **Time Scaling:** Timing constants and `CAPACITY` are injected at startup. Tests run at 10x speed by default while preserving real-clock concurrency:
  - `ENTRY_DECISION_LIMIT`: `2000 ms` → `200 ms`
  - `EXIT_OPEN_LIMIT`: `2000 ms` → `200 ms`
  - `BARRIER_TIMEOUT`: `3000 ms` → `300 ms`
  - `PASSAGE_TIMEOUT`: `5000 ms` → `500 ms`
  - `ALARM_LIMIT`: `1000 ms` → `100 ms`
- **Single-Command Verification:** `mvn test` compiles the project, runs all JUnit 5 scenario suites (including multi-run concurrency checks for `S5`/`S7`), invokes `tracecheck`, and enforces zero warnings from SpotBugs/Error Prone.