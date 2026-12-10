# AGENTS.md – Parking Lot Controller Guidelines

## 1. Source of Truth & Traceability
- `SPEC.md` defines all requirements (`J1`–`J2`, `A1`–`A3`, `E1`–`E4`), temporal properties (`P1`–`P6`), state machines (`EB1`–`EB12`, `XB1`–`XB9`, `LC1`–`LC4`), messages, and design decisions (`D1`–`D4`).
- `TEST.md` defines the test plan and ordered scenarios (`S1`–`S7`).
- Every state transition, property check, and test must include traceability comments citing the exact IDs from `SPEC.md` and `TEST.md`:
  - In production code: `// Implements: EB1, J1, P3`
  - In test code: `// Verifies: S1, P1, P2`
- If a requirement or state transition is ambiguous or missing, stop and ask for clarification or propose an update to `SPEC.md` before changing behavior.

## 2. Required Architecture (Java 21+)
- **Active Objects (3 OS Threads):** Run `EntryBarrier`, `ExitBarrier`, and `LotCoordinator` on three dedicated platform OS threads (`new Thread(...)`).
- **Single Bounded Inbox per Component:** Each component receives all messages (from sensors, timers, and other components) through one bounded `ArrayBlockingQueue` using blocking `take()` / `offer(..., timeout, unit)`.
- **Pure Decision Functions:** Implement each component's state machine as a deterministic function `(State, Event) -> (NextState, List<Action>)`. Decision functions must contain **no** I/O, thread operations, locks, or clock reads (`System.nanoTime()`, `Instant.now()`).
- **Timers (`D1`):** Schedule `BARRIER_TIMEOUT` and `PASSAGE_TIMEOUT` externally via returned `Action` objects. Attach a monotonically increasing `timerId` to each timer; when it expires, post `BarrierTimerExpired(timerId)` or `PassageTimerExpired(timerId)` back into the component's own inbox queue. Ignore expired timers whose `timerId` does not match the active timer (`EB12`, `XB9`).
- **Configurable Parameters:** Inject `CAPACITY` and all timing constants (`ENTRY_DECISION_LIMIT`, `EXIT_OPEN_LIMIT`, `BARRIER_TIMEOUT`, `PASSAGE_TIMEOUT`, `ALARM_LIMIT`) at startup so tests can run at scaled speeds (e.g., 10x faster).
- **Event Logging:** Log every inter-component message, sensor input, actuator command, and observable event (`SpaceCountUpdated`, `SpuriousExitIgnored`) with timestamps in the format expected by `tracecheck`.

## 3. Strictly Forbidden
- **No Virtual Threads or Thread Pools:** Do not use `Thread.ofVirtual()`, `Executors`, `CompletableFuture`, or reactive/async frameworks.
- **No Unbounded Queues:** Do not use `LinkedBlockingQueue` (without capacity), `ConcurrentLinkedQueue`, or unbounded lists as message queues.
- **No Shared Mutable State:** Do not share variables, locks (`synchronized`, `ReentrantLock`), or `Atomic*` counters across `EntryBarrier`, `ExitBarrier`, and `LotCoordinator` (except the thread-safe event logger and shutdown stop flag). `LotCoordinator` exclusively owns `free_spaces` (`D2`).
- **No Unapproved Libraries:** Use only the Java 21+ standard library, JUnit 5, and `tracecheck`. Do not add third-party dependencies to `pom.xml`.
- **No Unsafe Error Handling:** Do not write empty `catch` blocks, swallow `InterruptedException` without restoring the interrupt flag (`Thread.currentThread().interrupt()`), or silently drop queue messages on timeout without logging/handling the failure.
- **Never Edit Expected Logs to Pass Tests:** Never modify `.expected` scenario files to match broken controller output.

## 4. Test-First Workflow
1. Implement scenarios strictly in the order defined in `TEST.md` (`S1` → `S2` → ... → `S7`), one scenario per iteration.
2. **Red:** Add the scenario's `.input` and `.expected` files first and run `mvn test` to confirm the test fails.
3. **Green:** Implement only the state transitions and logic required to pass the new scenario while keeping all earlier scenarios green.
4. **Refactor & Verify:** Clean up code while keeping decision functions aligned line-by-line with `SPEC.md` Section 5.2.
5. **Quality Gate:** Before finishing any task, run `mvn test` and verify that all JUnit 5 tests, `tracecheck` log checks, and SpotBugs / Error Prone static analysis pass with zero failures and zero warnings.