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


## 5. Design

### 5.1 Structural Architecture

Three OS threads (`EntryBarrier`, `ExitBarrier`, and `LotCoordinator`) communicate only by sending messages to each receiver's single bounded blocking queue (`ArrayBlockingQueue`)[cite: 3, 4]. Sensors, actuators, and timers connect to the controller through these queues[cite: 4].

```mermaid
flowchart LR
    subgraph World["Simulated Hardware & Test Driver"]
        ES["Entry Sensors<br/>(car_detected, car_cleared,<br/>barrier_opened, barrier_closed)"]
        EA["Entry Actuators<br/>(barrier_cmd, display, alarm)"]
        XS["Exit Sensors<br/>(car_detected, car_cleared,<br/>barrier_opened, barrier_closed)"]
        XA["Exit Actuators<br/>(barrier_cmd, alarm)"]
        TMR["Timer Service<br/>(BarrierTimer, PassageTimer)"]
    end

    subgraph Controller["Parking Lot Controller (3 OS Threads)"]
        EBQ(["Entry Inbox<br/>(Bounded Queue)"])
        EB["EntryBarrier<br/>(Decision Function)"]

        LCQ(["Coordinator Inbox<br/>(Bounded Queue)"])
        LC["LotCoordinator<br/>(Decision Function,<br/>owns free_spaces)"]

        XBQ(["Exit Inbox<br/>(Bounded Queue)"])
        XB["ExitBarrier<br/>(Decision Function)"]
    end

    ES -->|sensor msgs| EBQ
    TMR -->|timeout msgs| EBQ
    EBQ --> EB
    EB -->|actuator cmds| EA
    EB -->|start/cancel timer| TMR
    EB -->|ReserveSpace / ReleaseSpace| LCQ

    XS -->|sensor msgs| XBQ
    TMR -->|timeout msgs| XBQ
    XBQ --> XB
    XB -->|actuator cmds| XA
    XB -->|start/cancel timer| TMR
    XB -->|ReleaseSpace| LCQ

    LCQ --> LC
    LC -->|SpaceReserved / LotFull| EBQ

```

---

### 5.2 State Machines

Each component decides with a function `(State, Event) -> (NextState, List<Action>)` that performs no I/O, locking, or clock reads.

#### EntryBarrier (`EB1`–`EB12`)

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> WAIT_SPACE : EB1: entry_car_detected / send ReserveSpace
    WAIT_SPACE --> OPENING : EB2: SpaceReserved / display(ENTER), cmd(OPEN), start BarrierTimer
    WAIT_SPACE --> FULL_HOLD : EB3: LotFull / display(FULL)
    FULL_HOLD --> IDLE : EB4: entry_car_cleared / display(IDLE)

    OPENING --> OPEN_WAIT_CLEAR : EB5: entry_barrier_opened / cancel BarrierTimer, start PassageTimer
    OPENING --> FAULT : EB6: BarrierTimerExpired / alarm(ON), display(FAULT), send ReleaseSpace

    OPEN_WAIT_CLEAR --> STALLED : EB7: PassageTimerExpired / alarm(ON)
    OPEN_WAIT_CLEAR --> CLOSING : EB8: entry_car_cleared / cancel PassageTimer, cmd(CLOSE), start BarrierTimer
    STALLED --> CLOSING : EB9: entry_car_cleared / cmd(CLOSE), start BarrierTimer

    CLOSING --> IDLE : EB10: entry_barrier_closed / cancel BarrierTimer, display(IDLE)
    CLOSING --> FAULT : EB11: BarrierTimerExpired / alarm(ON), display(FAULT)

```

* **EB12 (Ignored Events):** Any event not listed for the current state (such as duplicate sensor inputs or expired timers from an earlier state) is ignored without changing state.

#### ExitBarrier (`XB1`–`XB9`)

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> OPENING : XB1: exit_car_detected / cmd(OPEN), start BarrierTimer

    OPENING --> OPEN_WAIT_CLEAR : XB2: exit_barrier_opened / cancel BarrierTimer, start PassageTimer
    OPENING --> FAULT : XB3: BarrierTimerExpired / alarm(ON)

    OPEN_WAIT_CLEAR --> STALLED : XB4: PassageTimerExpired / alarm(ON)
    OPEN_WAIT_CLEAR --> CLOSING : XB5: exit_car_cleared / cancel PassageTimer, cmd(CLOSE), start BarrierTimer
    STALLED --> CLOSING : XB6: exit_car_cleared / cmd(CLOSE), start BarrierTimer

    CLOSING --> IDLE : XB7: exit_barrier_closed / cancel BarrierTimer, send ReleaseSpace
    CLOSING --> FAULT : XB8: BarrierTimerExpired / alarm(ON)

```

* **XB9 (Ignored Events):** Any event not listed for the current state (such as duplicate sensor inputs or expired timers from an earlier state) is ignored without changing state.

#### LotCoordinator (`LC1`–`LC4`)

`LotCoordinator` stays in one `ACTIVE` state and tracks `free_spaces` ($0 \le \text{free\_spaces} \le \text{CAPACITY}$).

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : init(free_spaces = CAPACITY)
    ACTIVE --> ACTIVE : LC1: ReserveSpace [free_spaces > 0] / free_spaces--, log SpaceCountUpdated, send SpaceReserved
    ACTIVE --> ACTIVE : LC2: ReserveSpace [free_spaces == 0] / send LotFull
    ACTIVE --> ACTIVE : LC3: ReleaseSpace [free_spaces < CAPACITY] / free_spaces++, log SpaceCountUpdated
    ACTIVE --> ACTIVE : LC4: ReleaseSpace [free_spaces == CAPACITY] / log SpuriousExitIgnored

```

---

### 5.3 Sequence Diagram – Main Scenario (`S1`: `J1` & `J2`)

```mermaid
sequenceDiagram
    autonumber
    participant HW as Simulated Hardware
    participant EB as EntryBarrier
    participant LC as LotCoordinator
    participant XB as ExitBarrier

    Note over EB,XB: J1: Vehicle 1 Enters (free_spaces = 2)
    HW->>EB: entry_car_detected
    EB->>LC: ReserveSpace
    LC->>LC: free_spaces: 2 -> 1 (SpaceCountUpdated(1))
    LC-->>EB: SpaceReserved
    EB->>HW: entry_display(ENTER)
    EB->>HW: entry_barrier_cmd(OPEN)
    HW-->>EB: entry_barrier_opened
    HW->>EB: entry_car_cleared
    EB->>HW: entry_barrier_cmd(CLOSE)
    HW-->>EB: entry_barrier_closed
    EB->>HW: entry_display(IDLE)

    Note over EB,XB: J2: Vehicle 1 Exits (free_spaces = 1)
    HW->>XB: exit_car_detected
    XB->>HW: exit_barrier_cmd(OPEN)
    HW-->>XB: exit_barrier_opened
    HW->>XB: exit_car_cleared
    XB->>HW: exit_barrier_cmd(CLOSE)
    HW-->>XB: exit_barrier_closed
    XB->>LC: ReleaseSpace
    LC->>LC: free_spaces: 1 -> 2 (SpaceCountUpdated(2))

```

---

### 5.4 Message Catalog

| Message | Sender | Receiver | Payload | Description |
| --- | --- | --- | --- | --- |
| `entry_car_detected` | Entry Sensor | `EntryBarrier` | — | Car arrived at entry.

 |
| `entry_car_cleared` | Entry Sensor | `EntryBarrier` | — | Car cleared entry barrier or backed away.

 |
| `entry_barrier_opened` | Entry Limit Switch | `EntryBarrier` | — | Entry barrier is fully open.

 |
| `entry_barrier_closed` | Entry Limit Switch | `EntryBarrier` | — | Entry barrier is fully closed.

 |
| `exit_car_detected` | Exit Sensor | `ExitBarrier` | — | Car arrived at exit.

 |
| `exit_car_cleared` | Exit Sensor | `ExitBarrier` | — | Car cleared exit barrier.

 |
| `exit_barrier_opened` | Exit Limit Switch | `ExitBarrier` | — | Exit barrier is fully open.

 |
| `exit_barrier_closed` | Exit Limit Switch | `ExitBarrier` | — | Exit barrier is fully closed.

 |
| `ReserveSpace` | `EntryBarrier` | `LotCoordinator` | — | Requests one free space before opening entry barrier. |
| `SpaceReserved` | `LotCoordinator` | `EntryBarrier` | — | Confirms one space was reserved. |
| `LotFull` | `LotCoordinator` | `EntryBarrier` | — | Denies entry because `free_spaces == 0`.

 |
| `ReleaseSpace` | `ExitBarrier` / `EntryBarrier` | `LotCoordinator` | — | Frees one space after exit (`J2`) or entry open jam (`E1`).

 |
| `BarrierTimerExpired` | Timer Service | `EntryBarrier` / `ExitBarrier` | `timerId` | `BARRIER_TIMEOUT` elapsed before limit-switch confirmation.

 |
| `PassageTimerExpired` | Timer Service | `EntryBarrier` / `ExitBarrier` | `timerId` | `PASSAGE_TIMEOUT` elapsed while car is still under barrier.

 |
| `entry_barrier_cmd` | `EntryBarrier` | Entry Actuator | `OPEN | CLOSE` | Commands entry barrier motor.

 |
| `entry_display` | `EntryBarrier` | Entry Sign | `IDLE | ENTER | FULL | FAULT` | Updates entry sign.

 |
| `exit_barrier_cmd` | `ExitBarrier` | Exit Actuator | `OPEN | CLOSE` | Commands exit barrier motor.

 |
| `alarm` | `EntryBarrier` / `ExitBarrier` | Alarm Actuator | `ON | OFF` | Turns the fault alarm on or off.

 |
| `SpaceCountUpdated` | `LotCoordinator` | Event Log | `free` (`int`) | Logs updated `free_spaces` count for `tracecheck` (`P1`).

 |
| `SpuriousExitIgnored` | `LotCoordinator` | Event Log | — | Logs an ignored `ReleaseSpace` when lot is already empty (`E4`).

 |

---

### 5.5 Shared Resource Protocol (`free_spaces`)

1. **Request & Reservation (`EB1` → `LC1`/`LC2`):** `EntryBarrier` does not read `free_spaces` directly. When `entry_car_detected` arrives, it sends `ReserveSpace` to `LotCoordinator`. Because `LotCoordinator` reads from one queue on one thread, concurrent `ReserveSpace` and `ReleaseSpace` messages (`A2`) are handled one at a time without locks.


2. **Release After Exit (`XB7` → `LC3`):** `ExitBarrier` sends `ReleaseSpace` only after `exit_barrier_closed` confirms the car has left and the exit barrier is down.
3. **Rollback on Entry Open Jam (`EB6` → `LC3`):** If `EntryBarrier` times out waiting for `entry_barrier_opened` (`E1`), the car never entered; `EB6` sends `ReleaseSpace` to return the reserved space. If `EntryBarrier` jams while *closing* (`EB11`), the car is already inside, so the space is kept reserved.


4. **Upper-Bound Check (`LC4`):** If `ReleaseSpace` arrives when `free_spaces == CAPACITY` (`E4`), `LotCoordinator` keeps `free_spaces == CAPACITY` and logs `SpuriousExitIgnored`.



---

### 5.6 Design Decisions

* **D1 (Timer Self-Messages & IDs):** Timers (`BARRIER_TIMEOUT`, `PASSAGE_TIMEOUT`) run outside the decision function via actions returned on transitions. Each timer gets an incrementing `timerId` and posts `BarrierTimerExpired(timerId)` or `PassageTimerExpired(timerId)` back into the component's queue when it fires. If a timer ID does not match the active timer, the event is ignored (`EB12`/`XB9`), preventing late timeouts from affecting a later step.


* **D2 (Single-Thread Ownership of `free_spaces`):** `LotCoordinator` owns `free_spaces` on its own thread instead of sharing a locked counter across threads. This fits the active-object structure and logs `SpaceCountUpdated` events in a single clear order.


* **D3 (Reserve Before Open):** `EntryBarrier` reserves a space *before* opening (`EB1` → `LC1` → `EB2`) rather than opening first. This prevents letting a car through when `free_spaces == 0` and keeps `0 <= free <= CAPACITY` (`P1`) true at all times.


* **D4 (Independent Lane Faults):** When a barrier fails to open or close (`EB6`, `EB11`, `XB3`, `XB8`), only that lane enters `FAULT` and turns on `alarm(ON)`. The other lane keeps running so cars inside the lot can still exit if the entry barrier jams.



