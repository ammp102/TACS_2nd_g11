# Project Retrospective – Group 11 (Parking Lot Controller)

## 1. What Worked Well

- **Model-Driven & Test-First Development:** Specifying the state machines (`EB1`–`EB12`, `XB1`–`XB9`, `LC1`–`LC4`) and temporal properties (`P1`–`P6`) in `SPEC.md` before coding gave the team and AI agents clear contracts. Writing test oracles (`.input` and `.expected`) before touching controller code prevented regression bugs and test pollution.
- **Pure Decision Functions:** Decoupling state transition logic into pure functions without I/O or threads (`EntryBarrierLogic`, `ExitBarrierLogic`, `LotCoordinatorLogic`) made the controller completely deterministic, straightforward to unit test, and easy to review against the Mermaid state diagrams.
- **Tracecheck & Event Logging:** The line-by-line event log comparison via `tracecheck.py` caught subtle causal ordering defects in concurrent execution (such as `S5` concurrent entry and exit) that standard assertion tests would easily miss.
- **Automated Verification Gate:** Embedding SpotBugs, strict compiler warnings (`-Xlint:all -Werror`), programmatic safety checks (`checkP1Safety`, `checkP2Safety`), and JUnit 5 in a single `mvn clean test` command provided instant verification.

---

## 2. What Did Not Work Well & Challenges Faced

- **Agent Hallucinations in Concurrency Oracles:** In early scenario drafts (`S5` and `S7`), AI agents generated physically or causally impossible event orders (e.g., releasing spaces before barrier closing confirmation or simultaneously scheduling contradictory sensor triggers). Human review of `tracecheck.py`'s `align()` algorithm was necessary to reject and correct them.
- **Timer Sharing & State Leaks:** The initial agent implementation shared a single `TimerService` instance across both barriers and used an artificial `100_000L` timer ID offset. This broke the rule against shared mutable state between independent barrier lanes and was subsequently refactored to give each barrier its own decoupled timer service.
- **Error Handling Edge Cases:** AI agents frequently relied on default unhandled exceptions or silent message drops when queues filled or threads received interrupts. Enforcing clean recovery and explicit logging required strict prompt constraints and code reviews.

---

## 3. Human-Agent Collaboration & Mistakes Caught

The team operated under a clear division of roles: human engineers owned specifications, requirements, design review, and final acceptance, while AI agents assisted with drafting scenario templates, boilerplate active-object scaffolding, and pure function stubs.

Key agent mistakes identified and corrected:
1. **Missing Coordinator Protocol Messages:** The agent omitted internal coordinator messages (`ReserveSpace`, `SpaceReserved`, `ReleaseSpace`) in the initial `S1` expected log.
2. **Causally Impossible Concurrency Branches:** In `S5a` and `S5b`, the agent placed `ReleaseSpace` prior to `exit_barrier_closed` and misaligned concurrent timestamps.
3. **Invalid Transition Triggers Under Idle Lane:** In `S7`, the agent scheduled duplicate `exit_car_detected` while the lane was `IDLE`, causing the barrier to open rather than testing the ignored-event transition (`XB9`).
4. **Shared Timer Mutex:** The agent created a single shared `TimerService` with locks across barrier runners, violating the active-object isolation principle.

---

## 4. Personal Reflections

### Andre
> *"Driving the test-first plan and scenario oracles reinforced the critical importance of formal specifications. When prompting agents for test oracles, without strict temporal boundary definitions, agents write expected outputs that accommodate the code's bugs rather than enforcing system requirements. Catching missing internal protocol messages in early iterations demonstrated that agentic generation requires rigorous human-in-the-loop review."*

### Carlos
> *"Building the Java active object skeleton and implementing the state-machine transitions test-first showed how cleanly separating pure decision functions (*Logic.java)from (*Runner.java) worked well for us.
Translating the state diagrams from SPEC.md one scenario at a time made it easy to trace every timer ID, actuator command, and ignored event against tracecheck.py. 
Working with the AI agent sped up the learning process, though I had to step in to replace a broken Maven/JDK setup and align early oracle logs with our message catalog.
"*

### Tomás
> *"Integrating the `ScenarioTest` harness with `tracecheck.py` and verifying the fault and concurrency scenarios (`S3`–`S7`) highlighted how subtle timing and static-analysis details can be in multi-threaded systems. Building the simulated hardware hooks and catching `tracecheck.py` label syntax bugs and concurrent thread interleavings in `S5a` and `S5b` made the temporal safety properties (`P1`–`P6`) concrete and testable rather than purely theoretical. I also had to resolve SpotBugs encapsulation warnings (`EI_EXPOSE_REP`/`EI_EXPOSE_REP2`) by replacing direct `EventLogger` references with `Consumer<String>` log sinks, as well as align local JDK/SpotBugs versions across WSL and Windows. Overall, working with the AI agent accelerated test-harness and transition implementation, provided every generated file was verified directly against `SPEC.md` and `tracecheck.py`."*
