# Agent Log – Group 11 (Parking Lot Controller)

This log tracks all significant AI-assisted tasks for the Parking Lot Controller project. Each entry records the tool/model, skill used, goal, context provided, prompt summary, accepted output, and any mistakes caught or changes rejected.

---

## Member A (Andre)

### Entry 1 – Draft `TEST.md` and `S1` Main Path Oracle
- **Tool & Model:** Gemini
- **Skill Used:** None
- **Goal:** Create the initial test plan (`TEST.md`) with acceptance criteria and ordered scenarios (`S1`–`S7`), plus the `S1` input and expected log files derived strictly from `SPEC.md`.
- **Context Provided:** `SPEC.md` (Sections 1–4), assignment handout (`TACS_202627_Assignment2.md`), and the team task schedule.
- **Prompt Summary:** Asked for next steps as Member A using Java 21+, then requested a bash script to create, commit, and push `TEST.md` and the `S1` scenario files.
- **What Was Accepted:** The acceptance criteria checklist, 7-scenario incremental plan (`S1`–`S7`), 10x time-scaling configuration, and initial `scenarios/S1_main_path.input` and `scenarios/S1_main_path.expected` files.
- **What Was Wrong / Corrected (Rejection #1):**
  - *Issue:* `S1_main_path.expected` initially omitted internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`), and `TEST.md` left state-machine transition IDs as `TBD` because `SPEC.md` Section 5 (Design) had not yet been merged.
  - *How Caught & Fixed:* Identified during alignment with Section 5.2 and 5.3 of `SPEC.md`; `TEST.md` was updated with exact transition IDs (`EB1`–`EB12`, `XB1`–`XB9`, `LC1`–`LC4`) before merging into `main`.

### Entry 2 – Draft `S2` and `S3` Oracle Scenarios
- **Tool & Model:** Gemini
- **Skill Used:** None
- **Goal:** Write independent oracle inputs and expected logs for `S2` (Lot Full & Space Freed Recovery) and `S3` (Stalled Vehicle Under Barrier) directly from `SPEC.md` without inspecting controller code.
- **Context Provided:** Updated `SPEC.md` (with Section 5 Design), `TEST.md`, `AGENTS.md`, `S1` scenario files, and the current `git log`.
- **Prompt Summary:** Shared the current repository state, requested the next oracle deliverables (`S2` and `S3`), and corrected the branch naming convention.
- **What Was Accepted:** `scenarios/S2_lot_full_recovery.{input,expected}` and `scenarios/S3_stalled_vehicle.{input,expected}`, covering transitions `EB3`, `EB4`, `LC2`, `EB7`, `EB9`, `XB4`, and `XB6`.
- **What Was Wrong / Corrected (Rejection #2):**
  - *Issue:* The generated bash script used a day-numbered branch name (`oracles/day3-s2-s3`) instead of a clean feature-based branch name.
  - *How Caught & Fixed:* Rejected the branch name during review and had the script regenerated using `oracles/s2-s3-scenarios`, then rebased onto `main` after the previous PR merged.

### Entry 3 – Implement `S2` & `S3` Controller Logic *(Upcoming – Controller Role)*
- **Tool & Model:** *(TBD – e.g., GitHub Copilot Agent Mode / Claude Code)*
- **Skill Used:** *(TBD)*
- **Goal:** Implement `S2` (`EB3`, `EB4`, `LC2`) and `S3` (`EB7`, `EB9`, `XB4`, `XB6`, `PassageTimer` with `timerId`) test-first in Java 21+.
- **Context Provided:** `SPEC.md`, `TEST.md`, `AGENTS.md`, and the existing Java skeleton.
- **Prompt Summary:** *(To be filled after execution)*
- **What Was Accepted:** *(To be filled after execution)*
- **What Was Wrong / Corrected:** *(To be filled after code review)*

---

## Member B (Carlos)

### Entry 1 – Generate Java 21 Active-Object Skeleton & Stubbed State Machines
- **Tool & Model:** Gemini
- **Skill Used:** None
- **Goal:** Generate the initial Java 21 project skeleton following the `airlock` active-object architecture (separate `*Logic.java` pure decision functions and `*Runner.java` OS threads with bounded `ArrayBlockingQueue`s) with stubbed decision methods for the Red-phase baseline.
- **Context Provided:** `SPEC.md`, `TEST.md`, `AGENTS.md`, `pom.xml`, and `tracecheck/tracecheck.py`.
- **Prompt Summary:** Requested the Java 21 skeleton, reviewed why the decision functions were stubbed (for Red-first verification) and whether all files were necessary, and chose to keep the separated `*Logic.java` / `*Runner.java` layout.
- **What Was Accepted:** `Config.java`, `Message.java`, `Action.java`, `EventLogger.java`, `TimerService.java`, stubbed `EntryBarrierLogic.java`, `ExitBarrierLogic.java`, `LotCoordinatorLogic.java`, thread wrappers (`*Runner.java`), `ParkingLotController.java`, and `ScenarioTest.java`.
- **What Was Wrong / Corrected (Rejection #1):**
  - *Issue:* Attempted to build the skeleton with `apt`-installed Maven, which bound to an older default JDK (`release version 21 not supported`) and pulled heavy plugin caches.
  - *How Caught & Fixed:* Rejected the Maven build setup, purged Maven and `~/.m2`, and replaced it with a single-command shell runner (`test.sh`) using `javac --release 21 -Xlint:all -Werror` and `junit-platform-console-standalone-1.11.4.jar`.

### Entry 2 – Adapt `S1` Expected Log & Implement `S1` Main-Path Transitions (Green)
- **Tool & Model:** Gemini
- **Skill Used:** None
- **Goal:** Align `scenarios/S1_main_path.expected` with `SPEC.md` message names and `tracecheck.py` timing syntax, then implement the `S1` main-path transitions (`EB1`, `EB2`, `EB5`, `EB8`, `EB10`, `LC1`, `XB1`, `XB2`, `XB5`, `XB7`, `LC3`) to pass `S1` test-first.
- **Context Provided:** Draft `S1_main_path.expected`, `SPEC.md` Section 5.2/5.4, `TEST.md`, and the Java 21 skeleton.
- **Prompt Summary:** Provided the initial `S1` expected log for adaptation, verified pre-implementation Red-phase steps, and requested the `S1` Green implementation across the three `*Logic.java` files.
- **What Was Accepted:** Adapted `scenarios/S1_main_path.expected` (with `ReserveSpace`, `SpaceReserved`, `ReleaseSpace`, `@ d1`/`@ d2` anchors, and `within 200 of d1`/`d2` bounds) and the pure `S1` state-transition implementations in `EntryBarrierLogic`, `ExitBarrierLogic`, and `LotCoordinatorLogic`.
- **What Was Wrong / Corrected (Rejection #2):**
  - *Issue:* The draft `S1_main_path.expected` placed `within ENTRY_DECISION_LIMIT` and `within EXIT_OPEN_LIMIT` inside `#` comments and used `SpaceCountUpdated(...)` instead of the `LotCoordinator` messages defined in `SPEC.md` Section 5.4, which would prevent `tracecheck.py` from enforcing `P3` and `P4`.
  - *How Caught & Fixed:* Caught during pre-Green oracle review; moved the scaled timing bounds (`within 200 of d1`, `within 200 of d2`) into active `tracecheck` assertions and aligned message names with `Message.java` before running the Green build.

---

## Member C (Tomás)

### Entry 1 – Draft `S4a`–`S4d` Barrier Jam Oracles
- **Tool & Model:** GitHub Copilot Agent Mode *(Model: Auto – mai-code-2-flash)*
- **Skill Used:** None
- **Goal:** Generate independent oracle `.input` and `.expected` files for Scenario `S4` (Entry/Exit Open & Close Barrier Jams: `EB6`, `EB11`, `XB3`, `XB8`) strictly from `SPEC.md`, `TEST.md`, and `tracecheck.py` without any implementation code in context.
- **Context Provided:** `SPEC.md`, `TEST.md`, `AGENTS.md`, `tracecheck/tracecheck.py`, and `scenarios/S1`–`S3`.
- **Prompt Summary:** Requested `S4` oracle files split into separate runs (`S4a`–`S4d`) because `FAULT` is a latched state, ensuring `EB6` rolls back `free_spaces` via `ReleaseSpace` while `EB11`, `XB3`, and `XB8` do not.
- **What Was Accepted:** `scenarios/S4a_entry_open_jam.{input,expected}`, `scenarios/S4b_entry_close_jam.{input,expected}`, `scenarios/S4c_exit_open_jam.{input,expected}`, and `scenarios/S4d_exit_close_jam.{input,expected}`.
- **What Was Wrong / Corrected (Rejection #1):**
    - *Issue:* The agent initially output codeblocks in chat instead of creating files, used unscaled millisecond bounds (`after 3000 of open_cmd within 4000 of open_cmd`) instead of the 10x-scaled values (`300` / `400` ms) required by `TEST.md` and `tracecheck.py`, wrapped `#` comments onto indented new lines, and left `initial free_spaces=2` in `S4c`/`S4d` (mixing exit jams with spurious exit on an empty lot).
    - *How Caught & Fixed:* Inspected `tracecheck.py` (which compares raw integers against `# <ms> ms` without auto-scaling) and rejected the unscaled bounds; had the agent write the files directly to `scenarios/` with `300`/`400` ms bounds, single-line inline `#` comments, and `initial free_spaces=1` for `S4c`/`S4d`.

---

### Entry 2 – Draft `S5a` & `S5b` Concurrent Entry/Exit Oracles
- **Tool & Model:** GitHub Copilot Agent Mode *(Model: Auto – mai-code-2-flash)*
- **Skill Used:** None
- **Goal:** Write independent oracle `.input` and `.expected` files for Scenario `S5` (concurrent entry and exit when `free_spaces=1` in `S5a` and `free_spaces=0` in `S5b`) using `tracecheck.py`'s `or` syntax for valid concurrent interleavings.
- **Context Provided:** `SPEC.md`, `TEST.md`, `AGENTS.md`, `tracecheck/tracecheck.py`, and `scenarios/S1`–`S4`.
- **Prompt Summary:** Requested `S5a_free_one.{input,expected}` and `S5b_free_zero.{input,expected}` covering `LC1`, `LC2`, and `LC3` under concurrent lane execution.
- **What Was Accepted:** `scenarios/S5a_free_one.{input,expected}` and `scenarios/S5b_free_zero.{input,expected}`.
- **What Was Wrong / Corrected (Rejection #2):**
    - *Issue:* Three defects were caught during oracle review: (1) a typo (`exit_car_car_detected`) in `S5b_free_zero.expected`; (2) causally impossible `or` branches placing `ReleaseSpace` before `exit_barrier_closed` (`XB7` only emits `ReleaseSpace` after closing); and (3) simultaneous `@0ms` timestamps in `S5a.input` paired with a sequential `S5a.expected` that placed `entry_barrier_closed` (`200ms`) before `exit_barrier_opened` (`50ms`), which fails `tracecheck.py`'s top-to-bottom `align()` matcher.
    - *How Caught & Fixed:* Traced `align()` in `tracecheck.py` against `SPEC.md` Section 5.2 (`XB7`, `EB1`); rejected the broken branches, staggered `S5a.input` exit timestamps by `+10ms` (`@10ms`, `@60ms`, `@160ms`, `@210ms`) for a deterministic chronological log, and staggered `S5b.input` (`@0ms` exit vs `@195ms` entry) so both `or` branches (`ReserveSpace` before vs. after `ReleaseSpace`) are genuinely reachable in valid chronological order.

---

### Entry 3 – Draft `S6` Spurious Exit & `S7` Boundary Stress Oracles
- **Tool & Model:** GitHub Copilot Agent Mode *(Model: Auto – mai-code-2-flash)*
- **Skill Used:** None
- **Goal:** Write independent oracle `.input` and `.expected` files for Scenario `S6` (Spurious Exit on Empty Lot, `LC4`) and Scenario `S7` (Boundary Stress across `0` and `CAPACITY` plus duplicate sensor triggers `EB12` and `XB9`).
- **Context Provided:** `SPEC.md`, `TEST.md`, `AGENTS.md`, `tracecheck/tracecheck.py`, and `scenarios/S1`–`S5`.
- **Prompt Summary:** Requested `S6_spurious_exit.{input,expected}` and `S7_boundary_stress.{input,expected}` verifying `E4`, `J1`, `J2`, `A1`, `A2`, and `P1`–`P4`.
- **What Was Accepted:** `scenarios/S6_spurious_exit.{input,expected}` (accepted on first pass) and `scenarios/S7_boundary_stress.{input,expected}` (accepted after fixes).
- **What Was Wrong / Corrected (Rejection #3):**
    - *Issue:* In `S7_boundary_stress`, the agent (1) placed duplicate `entry_car_detected` (`@420ms`) before `entry_barrier_cmd(CLOSE)` (`@400ms`) in `.expected`; (2) scheduled simultaneous `@650ms` entry and exit detections causing non-deterministic log ordering; and (3) tested `XB9` by sending `exit_car_detected` at `@1150ms` when the exit lane was `IDLE` (which triggers `XB1` to open the barrier rather than ignoring a duplicate sensor in `XB9`, leaving the barrier dangling open).
    - *How Caught & Fixed:* Verified transitions `EB12` and `XB9` in `SPEC.md` Section 5.2; rejected the `IDLE` trigger, moved the duplicate `exit_car_detected` to `@820ms` while the exit lane is `CLOSING`, staggered the `@650ms` arrival (`@650ms` entry / `@660ms` exit), and corrected the `entry_barrier_cmd(CLOSE)` vs. `entry_car_detected` event order.