# Retrospective – Group 11 (Parking Lot Controller)

## What Worked Well
- **Architecture Separation (`*Logic.java` vs. `*Runner.java`):** Keeping the state machines (`EntryBarrierLogic`, `ExitBarrierLogic`, `LotCoordinatorLogic`) as pure functions separate from the OS threads and `ArrayBlockingQueue` wrappers made line-by-line review against `SPEC.md` straightforward and kept concurrency isolated in `LotCoordinator`.
- **Test-First (`Red → Green`) Incrementality:** Writing `.input` and `.expected` scenarios from `SPEC.md` before coding each transition prevented the agent from generating monolithic, unverified state machines and made `tracecheck.py` immediately expose missing or misordered events.
- **Explicit Guardrails (`AGENTS.md`):** Specifying forbidden constructs (unbounded queues, shared mutable state, clock calls inside decision functions) kept generated code aligned with the `airlock` reference architecture.

## What Did Not Work Well
- **JDK Versioning & Project Layout:** Local JDK versions (Java 11 vs. Java 21) conflicted with Maven, and placing `ScenarioTest.java` under `src/main/java` temporarily blocked `mvn test` compilation.
- **Early Oracle / Design Drift:** Initial scenario expected logs (`S1` and `S2`) were drafted before `SPEC.md` Section 5 (Design) was finalized, omitting internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`, `SpaceCountUpdated`) and placing timing bounds inside `#` comments where `tracecheck.py` ignored them.

## What We Would Improve
- **Lock Down the Message Catalog Before Drafting Oracles:** Finalize all internal messages and `tracecheck` timing syntax in `SPEC.md` Section 5.4 before writing scenario `.expected` files so oracles do not need post-alignment.
- **Verify CI & Directory Layout Early:** Confirm the standard Maven directory layout (`src/main/java` vs. `src/test/java`) and Java 21 toolchain on Day 1 so every branch runs `mvn test` cleanly from the start.

## Human–Agent Collaboration
- Humans owned the specification (`SPEC.md`), temporal properties (`P1`–`P6`), test plan (`TEST.md`), and final code reviews, while AI agents (Gemini / Copilot / Claude) generated the Java 21 skeleton, test harness, and incremental state-transition implementations one scenario at a time.
- Rotating roles between oracle authoring, controller implementation, and code review ensured that the person writing or reviewing an expected log did not blindly copy agent-generated code behavior.

## Agent Mistakes Caught & How They Were Fixed
1. **Commented-Out Timing Assertions in `S1` & `S2` Oracles:** The agent placed `within ENTRY_DECISION_LIMIT` / `within EXIT_OPEN_LIMIT` inside `#` comments and omitted internal coordinator messages; fixed by converting them into active `tracecheck.py` assertions (`@ d1`, `within 200 of d1`).
2. **Incomplete `SPEC.md` Transition IDs & Branch Naming:** Initial `TEST.md` left transition IDs as `TBD` and used day-based branch names (`oracles/day3-s2-s3`); updated to exact IDs (`EB1`–`EB12`, `XB1`–`XB9`, `LC1`–`LC4`) and feature-based branches.
3. **Environment & Build Assumptions:** The agent assumed Maven defaulted to Java 21 and that `mvn test` could run while `ScenarioTest.java` was still in `src/main/java`; resolved by upgrading to JDK 21 and compiling isolated units with `javac --release 21 -Xlint:all -Werror`.
4. **Concurrency & State-Ownership Violations:** Agents introduced rogue `SpaceCountUpdated` logging in `EntryBarrierLogic`, causally impossible `or` branches in `S5`, and uncaught queue-timeout exceptions in timer threads; all were caught in code/oracle review against `SPEC.md` and `AGENTS.md`.

---

## Personal Reflections

### Member A – Andre
Starting in the Oracles role—drafting the requirements, temporal properties (`P1`–`P6`), `TEST.md`, and the `S1`–`S3` scenarios—forced me to think about timing bounds and edge cases before any code existed. When I rotated into implementing `LotCoordinatorLogic.java` (`LC1`–`LC4`), keeping the decision function pure made it straightforward to enforce `0 <= freeSpaces <= capacity` and verify every transition with unit tests. Working with AI agents sped up drafting and scripting, but I still had to review every output carefully: fixing branch names, aligning oracle logs with Section 5's message catalog, catching build blockers from misplaced test files, and resolving merge conflicts cleanly against `main`.

---

### Member B – Carlos
Building the Java active object skeleton and implementing the state-machine transitions test-first showed how cleanly separating pure decision functions (`*Logic.java`) from (`*Runner.java`) worked well for us. Translating the state diagrams from `SPEC.md` one scenario at a time made it easy to trace every timer ID, actuator command, and ignored event against `tracecheck.py`. Working with the AI agent sped up the learning process, though I had to step in to replace a broken Maven/JDK setup and align early oracle logs with our message catalog.

---

### Member C – Tomás
*(Write 3–5 sentences on your experience with repository/CI setup, concurrency/fault scenarios, and verifying code against `SPEC.md`.)*
