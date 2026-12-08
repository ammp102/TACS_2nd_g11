# Parking Lot Controller – Specification

## 1. Context

The parking lot controller manages vehicle entry and exit for a single-entry, single-exit parking lot with a fixed capacity (`CAPACITY`). It coordinates two concurrent barrier controllers (`EntryBarrier` and `ExitBarrier`) with a central coordinator (`LotCoordinator`) that owns the shared `free_spaces` counter.

### Users / External Actors
- **Entering driver:** Drives up to the entry lane, reads the entry display, and passes through the entry barrier when opened.
- **Exiting driver:** Drives up to the exit lane and passes through the exit barrier when opened.
- **Operator:** Monitors alarms if a barrier jams or a vehicle stalls under a barrier.

### Sensors (Inputs)
- `entry_car_detected`: Triggered when a vehicle arrives at the entry barrier zone.
- `entry_car_cleared`: Triggered when the vehicle has fully passed the entry barrier zone (or backed away when full).
- `entry_barrier_opened`: Limit switch confirming the entry barrier is fully open.
- `entry_barrier_closed`: Limit switch confirming the entry barrier is fully closed.
- `exit_car_detected`: Triggered when a vehicle arrives at the exit barrier zone.
- `exit_car_cleared`: Triggered when the vehicle has fully passed the exit barrier zone.
- `exit_barrier_opened`: Limit switch confirming the exit barrier is fully open.
- `exit_barrier_closed`: Limit switch confirming the exit barrier is fully closed.

### Actuators (Outputs)
- `entry_barrier_cmd(OPEN | CLOSE)`: Commands the entry barrier motor.
- `entry_display(IDLE | ENTER | FULL | FAULT)`: Updates the sign facing entering drivers.
- `exit_barrier_cmd(OPEN | CLOSE)`: Commands the exit barrier motor.
- `alarm(ON | OFF)`: Signals an operator-level fault condition.

---

## 2. Functional Requirements

### User Journeys
- **J1 (Vehicle Entry):** When a car is detected at the entry and at least one space is free, the controller reserves a space, sets `entry_display(ENTER)`, opens the entry barrier, waits for the car to clear the barrier zone, and closes the barrier.
- **J2 (Vehicle Exit):** When a car is detected at the exit, the controller opens the exit barrier, waits for the car to clear the barrier zone, closes the barrier, and releases one free space.

### Alternative Flows
- **A1 (Lot Full – extends J1):** If `free_spaces == 0` when `entry_car_detected` arrives, the controller keeps the entry barrier closed and sets `entry_display(FULL)` until `entry_car_cleared` returns the entry controller to idle (`entry_display(IDLE)`).
- **A2 (Concurrent Entry and Exit – extends J1, J2):** When vehicles arrive at the entry and exit lanes simultaneously, both barriers operate concurrently on independent threads while serializing space reservations and releases through `LotCoordinator`.
- **A3 (Space Freed While Full – extends A1, J2):** After a car is shown `FULL` and clears the entry sensor, if another car exits and releases a space, the next `entry_car_detected` succeeds under J1.

### Exception & Fault Flows
- **E1 (Entry Barrier Jam – in J1):** If `entry_barrier_opened` or `entry_barrier_closed` is not received within `BARRIER_TIMEOUT` of the corresponding command, the controller triggers `alarm(ON)`, sets `entry_display(FAULT)`, releases the reserved space (if it failed to open), and enters a latched `FAULT` state for the entry lane.
- **E2 (Exit Barrier Jam – in J2):** If `exit_barrier_opened` or `exit_barrier_closed` is not received within `BARRIER_TIMEOUT` of the corresponding command, the controller triggers `alarm(ON)` and enters a latched `FAULT` state for the exit lane.
- **E3 (Vehicle Stalled Under Barrier – in J1, J2):** If `entry_car_cleared` or `exit_car_cleared` is not received within `PASSAGE_TIMEOUT` after the barrier confirms open, the controller keeps the barrier open (does not issue `CLOSE`) and triggers `alarm(ON)`; once the car eventually clears, the barrier closes normally.
- **E4 (Spurious Exit on Empty Lot – in J2):** If `LotCoordinator` receives a space release when `free_spaces == CAPACITY`, it keeps `free_spaces == CAPACITY` (does not increment past capacity) and logs `SpuriousExitIgnored`.

---

## 3. Non-Functional Requirements (Temporal Properties)

### Timing and Configuration Constants
| Constant | Default Value | Meaning |
| :--- | :--- | :--- |
| `CAPACITY` | `2` | Maximum vehicles allowed in the lot (kept small for exhaustive boundary tests) |
| `ENTRY_DECISION_LIMIT` | `2 s` | Max time from `entry_car_detected` to `entry_barrier_cmd(OPEN)` or `entry_display(FULL)` |
| `EXIT_OPEN_LIMIT` | `2 s` | Max time from `exit_car_detected` to `exit_barrier_cmd(OPEN)` |
| `BARRIER_TIMEOUT` | `3 s` | Max time allowed for a barrier to confirm `OPENED` or `CLOSED` |
| `PASSAGE_TIMEOUT` | `5 s` | Max time a car may remain under an open barrier before raising an alarm |
| `ALARM_LIMIT` | `1 s` | Max time after a timeout expires to emit `alarm(ON)` |

### Properties
- **P1 (Safety – Capacity Bounds):** Every logged `SpaceCountUpdated(free)` event satisfies `0 <= free <= CAPACITY`.
  - *Hazard guarded against:* Overbooking the lot (physical gridlock/collision) or corrupting free-space availability.
- **P2 (Safety – Never Close on a Car):** Neither `entry_barrier_cmd(CLOSE)` nor `exit_barrier_cmd(CLOSE)` is ever logged between a `*_car_detected` event and its matching `*_car_cleared` event.
  - *Hazard guarded against:* Crushing or damaging a vehicle under a closing barrier.
- **P3 (Bounded Response – Entry Decision):** Within `ENTRY_DECISION_LIMIT` of `entry_car_detected`, either `entry_barrier_cmd(OPEN)` or `entry_display(FULL)` is logged.
  - *Hazard guarded against:* Entering vehicles waiting indefinitely with no barrier action or feedback.
  - *Assumptions:* Holds provided `EntryBarrier` is in `IDLE` (not in `FAULT` and no prior car is still clearing) and `LotCoordinator` is responsive.
- **P4 (Bounded Response – Exit Opening):** Within `EXIT_OPEN_LIMIT` of `exit_car_detected`, `exit_barrier_cmd(OPEN)` is logged.
  - *Hazard guarded against:* Vehicles trapped inside the parking lot.
  - *Assumptions:* Holds provided `ExitBarrier` is in `IDLE` (not in `FAULT` and no prior car is still clearing).
- **P5 (Fault Response – Barrier Jam Detection):** If `entry_barrier_cmd(OPEN/CLOSE)` or `exit_barrier_cmd(OPEN/CLOSE)` is not followed by its matching limit-switch confirmation within `BARRIER_TIMEOUT`, `alarm(ON)` is logged within `BARRIER_TIMEOUT + ALARM_LIMIT`.
  - *Hazard guarded against:* Unnoticed mechanical failure leaving a lane stuck open or closed.
  - *Assumptions:* Holds provided the system clock and timer notifications operate normally.
- **P6 (Fault Response – Stalled Vehicle Detection):** If a barrier confirms `OPENED` and `*_car_cleared` is not logged within `PASSAGE_TIMEOUT`, `alarm(ON)` is logged within `PASSAGE_TIMEOUT + ALARM_LIMIT` while the barrier remains open.
  - *Hazard guarded against:* Silent blockage of a lane or unsafe forced closing on a stalled car.
  - *Assumptions:* Holds provided the presence sensor continues reporting the car as present and the clock operates normally.

---

## 4. Constraints, Assumptions, and Exclusions

### Constraints
- Follows the `airlock` active-object reference architecture: three dedicated OS threads (`EntryBarrier`, `ExitBarrier`, `LotCoordinator`), each with a single bounded blocking inbox queue.
- Each component's state machine is implemented as a pure decision function (no I/O, threading, or direct clock reads).
- All timing constants and `CAPACITY` are injected at startup to support accelerated test runs (e.g., 10x speed).
- Uses only the chosen language's standard library and test framework.

### Environment Assumptions
- Vehicles pass single-file through each barrier (no tailgating within a single open/close cycle).
- Presence sensors do not produce false `*_car_cleared` events while a car is physically beneath a barrier.
- A driver shown `FULL` eventually backs off the entry sensor, generating `entry_car_cleared`, before another entry attempt occurs.
- Initial state at startup: both barriers are closed, both lanes are clear, and `free_spaces == CAPACITY`.

### Exclusions (Out of Scope)
- Ticketing, payment kiosks, or license-plate recognition.
- Multiple entry or exit lanes.
- Automatic recovery or manual reset from a `FAULT` state (requires controller restart).
- Tailgating detection or reversing mid-passage after a barrier opens.
- Persistent storage of `free_spaces` across power cycles.