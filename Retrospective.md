# Retrospective – Group 11 (Parking Lot Controller)

## What Worked Well
- **Architecture Separation (`*Logic.java` vs. `*Runner.java`):** Keeping the state machines (`EntryBarrierLogic`, `ExitBarrierLogic`, `LotCoordinatorLogic`) as pure functions separate from the OS threads and `ArrayBlockingQueue` wrappers made line-by-line review against `SPEC.md` straightforward and kept concurrency isolated in `LotCoordinator`.
- **Test-First (`Red → Green`) Incrementality:** Writing `.input` and `.expected` scenarios from `SPEC.md` before coding each transition prevented the agent from generating monolithic, unverified state machines and made `tracecheck.py` immediately expose missing or misordered events.
- **Explicit Guardrails (`AGENTS.md`):** Specifying forbidden constructs (unbounded queues, shared mutable state, clock calls inside decision functions) kept generated code aligned with the `airlock` reference architecture.

## What Did Not Work Well
- **JDK versioning**: Jdk versions conflicted with maven.
- **Early Oracle / Design Drift:** Initial scenario expected logs (`S1` and `S2`) were drafted before `SPEC.md` Section 5 (Design) was finalized, omitting internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`, `SpaceCountUpdated`) and placing timing bounds inside `#` comments where `tracecheck.py` ignored them.

## What We Would Improve
- **Lock Down the Message Catalog Before Drafting Oracles:** Finalize all internal messages and `tracecheck` timing syntax in `SPEC.md` Section 5.4 before writing scenario `.expected` files so oracles do not need post alignment.


## Human–Agent Collaboration
- Humans owned the specification (`SPEC.md`), temporal properties (`P1`–`P6`), test plan (`TEST.md`), and final code reviews, while AI agents (Gemini / Copilot) generated the Java 21 skeleton, test harness, and incremental state-transition implementations one scenario at a time.
- Rotating roles between oracle authoring, controller implementation, and code review ensured that the person writing or reviewing an expected log did not blindly copy agent-generated code behavior.

## Agent Mistakes Caught & How They Were Fixed
1. **Commented-Out Timing Assertions in `S1` & `S2` Oracles:** The agent placed `within ENTRY_DECISION_LIMIT` / `within EXIT_OPEN_LIMIT` inside `#` comments and used `SpaceCountUpdated` in place of coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`). 
2. **Incomplete `SPEC.md` Transition IDs in Initial `TEST.md`:** The agent left transition mappings as `TBD` and used day-based branch names (`oracles/day3-s2-s3`).
3. **Environment Assumption in Build Setup:** The agent assumed Maven would default to Java 21.

---

## Personal Reflections

### Student 1 – Carlos (Member A)

Building the Java active object skeleton and implementing the state-machine transitions test-first showed how cleanly separating pure decision functions (*Logic.java)from (*Runner.java) worked well for us.
Translating the state diagrams from SPEC.md one scenario at a time made it easy to trace every timer ID, actuator command, and ignored event against tracecheck.py. 
Working with the AI agent sped up the learning process, though I had to step in to replace a broken Maven/JDK setup and align early oracle logs with our message catalog.

---

### Student 2 – Member B
*(Write 3–5 sentences on your experience building the Java 21 active-object skeleton, debugging build/oracle mismatches, and implementing transitions test-first.)*

---

### Student 3 – Member C
*(Write 3–5 sentences on your experience with repository/CI setup, concurrency/fault scenarios, and verifying code against `SPEC.md`.)*