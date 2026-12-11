# Project Retrospective – Group 11 (Parking Lot Controller)

## 1. What Worked Well

- **Model-Driven & Test-First Development:** Specifying the state machines (`EB1`–`EB12`, `XB1`–`XB9`, `LC1`–`LC4`) and temporal properties (`P1`–`P6`) in `SPEC.md` before coding gave the team and AI agents clear contracts. Writing test oracles (`.input` and `.expected`) before touching controller code prevented regression bugs and test pollution.
- **Pure Decision Functions:** Decoupling state transition logic into pure functions without I/O or threads (`EntryBarrierLogic`, `ExitBarrierLogic`, `LotCoordinatorLogic`) made the controller completely deterministic, straightforward to unit test, and easy to review against the Mermaid state diagrams.
- **Tracecheck & Event Logging:** The line-by-line event log comparison via `tracecheck.py` caught subtle causal ordering defects in concurrent execution (such as `S5` concurrent entry and exit) that standard assertion tests would easily miss.
- **Automated Verification Gate:** Embedding SpotBugs, strict compiler warnings (`-Xlint:all -Werror`), programmatic safety checks (`checkP1Safety`, `checkP2Safety`), and JUnit 5 in a single `mvn clean test` command provided instant verification.
- **Architecture Separation (`*Logic.java` vs. `*Runner.java`):** Keeping state machines purely functional while isolating active-object OS threads and bounded blocking queues (`ArrayBlockingQueue`) in runner classes kept concurrency strictly bounded and easy to reason about.

---

## 2. What Did Not Work Well & Challenges Faced

- **Agent Hallucinations in Concurrency Oracles:** In early scenario drafts (`S5` and `S7`), AI agents generated physically or causally impossible event orders (e.g., releasing spaces before barrier closing confirmation or simultaneously scheduling contradictory sensor triggers). Human review of `tracecheck.py`'s `align()` algorithm was necessary to reject and correct them.
- **Timer Sharing & State Leaks:** The initial agent implementation shared a single `TimerService` instance across both barriers and used an artificial `100_000L` timer ID offset. This broke the rule against shared mutable state between independent barrier lanes and was subsequently refactored to give each barrier its own decoupled timer service.
- **Missing Transitions in Incomplete Slices:** Generating state machines across incremental iterations left edge-case transitions unhandled (such as `EB6`, `EB7`, `EB9`, and `EB11` in `EntryBarrierLogic.java`), causing silent test timeouts during passage stall and barrier jam tests until audited against `SPEC.md`.
- **Early Oracle / Design Drift:** Initial scenario expected logs (`S1` and `S2`) were drafted before `SPEC.md` Section 5 (Design) was finalized, omitting internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`, `SpaceCountUpdated`) and placing timing bounds inside `#` comments where `tracecheck.py` ignored them.
- **JDK Versioning & Project Layout:** Local JDK versions (Java 11 vs. Java 21) conflicted with Maven, and placing `ScenarioTest.java` under `src/main/java` temporarily blocked `mvn test` compilation.
- **Error Handling Edge Cases:** AI agents frequently relied on default unhandled exceptions or silent message drops when queues filled or threads received interrupts. Enforcing clean recovery and explicit logging required strict prompt constraints and code reviews.

---

## 3. What We Would Improve

- **Lock Down the Message Catalog Before Drafting Oracles:** Finalize all internal messages and `tracecheck` timing syntax in `SPEC.md` Section 5.4 before writing scenario `.expected` files so oracles do not need post-alignment.
- **Verify CI & Directory Layout Early:** Confirm standard Maven directory layout (`src/main/java` vs. `src/test/java`) and Java 21 toolchain on Day 1 so every branch runs `mvn test` cleanly from the start.
- **Automate Expected-Log Validation:** Run syntax and sanity linters on `.expected` files (e.g., verifying `@ label` vs `label:` anchor syntax) before committing them to avoid syntax parsing aborts.

---

## 4. Human-Agent Collaboration & Mistakes Caught

The team operated under a clear division of roles: human engineers owned specifications, requirements, design review, and final acceptance, while AI agents assisted with drafting scenario templates, boilerplate active-object scaffolding, and pure function stubs.

Key agent mistakes identified and corrected:
1. **Commented-Out Timing Assertions in `S1` & `S2` Oracles:** The agent placed `within ENTRY_DECISION_LIMIT` / `within EXIT_OPEN_LIMIT` inside `#` comments and omitted internal coordinator messages; fixed by converting them into active `tracecheck.py` assertions (`d1:`, `within 200 of d1`).
2. **Missing Coordinator Protocol Messages:** The agent omitted internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`) in the initial `S1` expected log.
3. **Causally Impossible Concurrency Branches:** In `S5a` and `S5b`, the agent placed `ReleaseSpace` prior to `exit_barrier_closed`, omitted `entry_display(IDLE)` transitions, and misaligned concurrent timestamps.
4. **Invalid Transition Triggers Under Idle Lane:** In `S7`, the agent scheduled duplicate `exit_car_detected` while the lane was `IDLE`, causing the barrier to open rather than testing the ignored-event transition (`XB9`).
5. **Shared Timer Mutex:** The agent created a single shared `TimerService` with locks across barrier runners, violating the active-object isolation principle.
6. **Unimplemented Entry Barrier Fault Transitions:** The agent omitted `EB6`, `EB7`, `EB9`, and `EB11` in `EntryBarrierLogic`, leaving timer expiration events unhandled.

---

## 5. Personal Reflections

### Member A – Andre
Starting in the Oracles role—drafting the requirements, temporal properties (`P1`–`P6`), `TEST.md`, and the `S1`–`S3` scenarios—forced me to think about timing bounds and edge cases before any code existed. When I rotated into implementing `LotCoordinatorLogic.java` (`LC1`–`LC4`), keeping the decision function pure made it straightforward to enforce `0 <= freeSpaces <= capacity` and verify every transition with unit tests. Working with AI agents sped up drafting and scripting, but I still had to review every output carefully: fixing branch names, aligning oracle logs with Section 5's message catalog, catching build blockers from misplaced test files, and resolving merge conflicts cleanly against `main`.

---

### Member B – Carlos
Building the Java active object skeleton and implementing the state-machine transitions test-first showed how cleanly separating pure decision functions (`*Logic.java`) from (`*Runner.java`) worked well for us. Translating the state diagrams from `SPEC.md` one scenario at a time made it easy to trace every timer ID, actuator command, and ignored event against `tracecheck.py`. Working with the AI agent sped up the learning process, though I had to step in to replace a broken Maven/JDK setup and align early oracle logs with our message catalog.

---

### Member C – Tomás
Integrating the `ScenarioTest` harness with `tracecheck.py` and verifying the fault and concurrency scenarios (`S3`–`S7`) highlighted how subtle timing and static-analysis details can be in multi-threaded systems. Building the simulated hardware hooks and catching `tracecheck.py` label syntax bugs and concurrent thread interleavings in `S5a` and `S5b` made the temporal safety properties (`P1`–`P6`) concrete and testable rather than purely theoretical. I also had to resolve SpotBugs encapsulation warnings (`EI_EXPOSE_REP`/`EI_EXPOSE_REP2`) by replacing direct `EventLogger` references with `Consumer<String>` log sinks, as well as align local JDK/SpotBugs versions across WSL and Windows. Overall, working with the AI agent accelerated test-harness and transition implementation, provided every generated file was verified directly against `SPEC.md` and `tracecheck.py`.
