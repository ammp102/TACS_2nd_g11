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

## Member B
*(To be filled by Member B – Design, Java Skeleton, `S1` Controller, and Infra rotation)*

---

## Member C
*(To be filled by Member C – Repo/CI/Linter setup, `airlock` harness, `S4`–`Sn` Oracles rotation)*