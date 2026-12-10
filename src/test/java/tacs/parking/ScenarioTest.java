package tacs.parking;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * End-to-end scenario test runner integrating fake hardware and tracecheck.py.
 * Verifies: TEST.md Section 2 & 3, S1-S7, P1-P6
 */
class ScenarioTest {

    private static final Pattern INPUT_LINE = Pattern.compile("^@(\\d+)ms\\s+(\\S+)$");
    private static final Pattern INITIAL_FREE_PATTERN = Pattern.compile("initial\\s+free_spaces\\s*=\\s*(\\d+)");
    private static final Pattern FAULT_SUPPRESS_PATTERN = Pattern.compile("Fault\\s+hook:\\s*suppress\\s+(\\S+)");
    private static final Pattern SPACE_COUNT_PATTERN = Pattern.compile("^SpaceCountUpdated\\((-?\\d+)\\)\\s*#.*$");
    private static final Pattern EVENT_LINE_PATTERN = Pattern.compile("^(\\S+)\\s*#.*$");

    private static final int SCALE_FACTOR = 10;
    private static final long BARRIER_TRAVEL_MS = 50L; // 500ms unscaled at 10x

    private record TimedInput(long scaledDelayMs, String eventName) {}

    private record ParsedScenario(
            List<TimedInput> inputs,
            int initialFreeSpaces,
            Set<String> suppressedHardwareEvents
    ) {}

    @Test
    void testS1MainPath() throws Exception {
        runScenario("S1_main_path");
    }

    @Test
    void testS2LotFullRecovery() throws Exception {
        runScenario("S2_lot_full_recovery");
    }

    @Test
    void testS3StalledVehicle() throws Exception {
        runScenario("S3_stalled_vehicle");
    }

    @Test
    void testS4aEntryOpenJam() throws Exception {
        runScenario("S4a_entry_open_jam");
    }

    @Test
    void testS4bEntryCloseJam() throws Exception {
        runScenario("S4b_entry_close_jam");
    }

    @Test
    void testS4cExitOpenJam() throws Exception {
        runScenario("S4c_exit_open_jam");
    }

    @Test
    void testS4dExitCloseJam() throws Exception {
        runScenario("S4d_exit_close_jam");
    }

    @Test
    void testS5aConcurrentFreeOne() throws Exception {
        runScenario("S5a_free_one");
    }

    @Test
    void testS5bConcurrentFreeZero() throws Exception {
        runScenario("S5b_free_zero");
    }

    @Test
    void testS6SpuriousExit() throws Exception {
        runScenario("S6_spurious_exit");
    }

    @Test
    void testS7BoundaryStress() throws Exception {
        runScenario("S7_boundary_stress");
    }

    private void runScenario(String scenarioName) throws Exception {
        Path inputPath = Path.of("scenarios", scenarioName + ".input");
        Path expectedPath = Path.of("scenarios", scenarioName + ".expected");
        Path actualPath = Path.of("target", "actual-logs", scenarioName + ".actual");

        ParsedScenario scenario = parseScenario(inputPath, Config.defaultScaled10x().capacity());
        boolean hasAlternatives = Files.readAllLines(expectedPath, StandardCharsets.UTF_8).stream()
                .anyMatch(l -> l.split("#", 2)[0].trim().equals("or"));
        boolean isMultiRunScenario = scenarioName.startsWith("S5") || scenarioName.startsWith("S7");
        String repeatEnv = System.getenv("REPEAT");
        int runs = repeatEnv != null ? Integer.parseInt(repeatEnv) : (hasAlternatives || isMultiRunScenario ? 5 : 1);

        for (int attempt = 1; attempt <= runs; attempt++) {
            executeSingleRun(scenarioName, scenario, expectedPath, actualPath);
        }
    }

    private void executeSingleRun(
            String scenarioName,
            ParsedScenario scenario,
            Path expectedPath,
            Path actualPath
    ) throws Exception {
        Config config = Config.defaultScaled10x();
        final ParkingLotController[] holder = new ParkingLotController[1];

        ParkingLotController controller = new ParkingLotController(
                config,
                scenario.initialFreeSpaces(),
                action -> {
                    ParkingLotController ctrl = holder[0];
                    if (ctrl == null) {
                        return;
                    }
                    if (action instanceof Action.EntryBarrierCmd cmd) {
                        if (cmd.direction() == Action.BarrierDirection.OPEN
                                && !scenario.suppressedHardwareEvents().contains("entry_barrier_opened")) {
                            scheduleFakeHardware(() -> ctrl.sendToEntry(new Message.EntryBarrierOpened()));
                        } else if (cmd.direction() == Action.BarrierDirection.CLOSE
                                && !scenario.suppressedHardwareEvents().contains("entry_barrier_closed")) {
                            scheduleFakeHardware(() -> ctrl.sendToEntry(new Message.EntryBarrierClosed()));
                        }
                    } else if (action instanceof Action.ExitBarrierCmd cmd) {
                        if (cmd.direction() == Action.BarrierDirection.OPEN
                                && !scenario.suppressedHardwareEvents().contains("exit_barrier_opened")) {
                            scheduleFakeHardware(() -> ctrl.sendToExit(new Message.ExitBarrierOpened()));
                        } else if (cmd.direction() == Action.BarrierDirection.CLOSE
                                && !scenario.suppressedHardwareEvents().contains("exit_barrier_closed")) {
                            scheduleFakeHardware(() -> ctrl.sendToExit(new Message.ExitBarrierClosed()));
                        }
                    }
                }
        );
        holder[0] = controller;

        controller.start();
        try {
            long startNanos = System.nanoTime();
            for (TimedInput input : scenario.inputs()) {
                long targetNanos = startNanos + input.scaledDelayMs() * 1_000_000L;
                long waitMs = (targetNanos - System.nanoTime()) / 1_000_000L;
                if (waitMs > 0) {
                    Thread.sleep(waitMs);
                }
                dispatchInput(controller, input.eventName());
            }
            long drainMs = scenario.suppressedHardwareEvents().isEmpty() ? 600L : 500L;
            Thread.sleep(drainMs);
        } finally {
            controller.stop();
        }

        List<String> entries = controller.getLogEntries();
        controller.writeLogToFile(actualPath);

        assertNull(checkP1Safety(entries, config.capacity()), "P1 violated in " + scenarioName);
        assertNull(checkP2Safety(entries), "P2 violated in " + scenarioName);
        runTracecheck(expectedPath, actualPath);
    }

    private static String checkP1Safety(List<String> entries, int capacity) {
        for (String line : entries) {
            Matcher m = SPACE_COUNT_PATTERN.matcher(line.trim());
            if (m.matches()) {
                int free = Integer.parseInt(m.group(1));
                if (free < 0 || free > capacity) {
                    return "P1 broken: free_spaces=" + free + " outside [0, " + capacity + "] in line: " + line;
                }
            }
        }
        return null;
    }

    private static String checkP2Safety(List<String> entries) {
        boolean entryCarPresent = false;
        boolean exitCarPresent = false;

        for (String line : entries) {
            Matcher m = EVENT_LINE_PATTERN.matcher(line.trim());
            if (!m.matches()) {
                continue;
            }
            String ev = m.group(1);
            if ("entry_car_detected".equals(ev)) {
                entryCarPresent = true;
            } else if ("entry_car_cleared".equals(ev)) {
                entryCarPresent = false;
            } else if ("exit_car_detected".equals(ev)) {
                exitCarPresent = true;
            } else if ("exit_car_cleared".equals(ev)) {
                exitCarPresent = false;
            } else if ("entry_barrier_cmd(CLOSE)".equals(ev)) {
                if (entryCarPresent) {
                    return "P2 broken: entry barrier commanded CLOSE while car is present: " + line;
                }
            } else if ("exit_barrier_cmd(CLOSE)".equals(ev)) {
                if (exitCarPresent) {
                    return "P2 broken: exit barrier commanded CLOSE while car is present: " + line;
                }
            }
        }
        return null;
    }

    private void scheduleFakeHardware(Runnable task) {
        Thread hwThread = new Thread(() -> {
            try {
                Thread.sleep(BARRIER_TRAVEL_MS);
                task.run();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "FakeHardware-Thread");
        hwThread.setDaemon(true);
        hwThread.start();
    }

    private ParsedScenario parseScenario(Path inputPath, int defaultCapacity) throws IOException {
        List<TimedInput> inputs = new ArrayList<>();
        int initialFreeSpaces = defaultCapacity;
        Set<String> suppressed = new HashSet<>();

        for (String raw : Files.readAllLines(inputPath, StandardCharsets.UTF_8)) {
            int hashIdx = raw.indexOf('#');
            if (hashIdx >= 0) {
                String comment = raw.substring(hashIdx + 1);
                Matcher freeMatcher = INITIAL_FREE_PATTERN.matcher(comment);
                if (freeMatcher.find()) {
                    initialFreeSpaces = Integer.parseInt(freeMatcher.group(1));
                }
                Matcher faultMatcher = FAULT_SUPPRESS_PATTERN.matcher(comment);
                if (faultMatcher.find()) {
                    suppressed.add(faultMatcher.group(1).trim());
                }
            }

            String line = (hashIdx >= 0 ? raw.substring(0, hashIdx) : raw).trim();
            if (line.isEmpty()) {
                continue;
            }
            Matcher m = INPUT_LINE.matcher(line);
            if (!m.matches()) {
                throw new IllegalArgumentException("Invalid input line in " + inputPath + ": " + raw);
            }
            long unscaledMs = Long.parseLong(m.group(1));
            inputs.add(new TimedInput(unscaledMs / SCALE_FACTOR, m.group(2)));
        }
        inputs.sort(Comparator.comparingLong(TimedInput::scaledDelayMs));
        return new ParsedScenario(List.copyOf(inputs), initialFreeSpaces, Set.copyOf(suppressed));
    }

    private void dispatchInput(ParkingLotController controller, String eventName) {
        switch (eventName) {
            case "entry_car_detected" -> controller.sendToEntry(new Message.EntryCarDetected());
            case "entry_car_cleared" -> controller.sendToEntry(new Message.EntryCarCleared());
            case "entry_barrier_opened" -> controller.sendToEntry(new Message.EntryBarrierOpened());
            case "entry_barrier_closed" -> controller.sendToEntry(new Message.EntryBarrierClosed());
            case "exit_car_detected" -> controller.sendToExit(new Message.ExitCarDetected());
            case "exit_car_cleared" -> controller.sendToExit(new Message.ExitCarCleared());
            case "exit_barrier_opened" -> controller.sendToExit(new Message.ExitBarrierOpened());
            case "exit_barrier_closed" -> controller.sendToExit(new Message.ExitBarrierClosed());
            default -> throw new IllegalArgumentException("Unknown scenario input event: " + eventName);
        }
    }

    private void runTracecheck(Path expectedPath, Path actualPath) throws Exception {
        String pythonCmd = System.getenv().getOrDefault(
                "PYTHON",
                System.getProperty("os.name").toLowerCase().contains("win") ? "python" : "python3"
        );
        ProcessBuilder pb = new ProcessBuilder(
                pythonCmd,
                Path.of("tracecheck", "tracecheck.py").toString(),
                expectedPath.toString(),
                actualPath.toString()
        );
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();
        assertEquals(0, exitCode, "tracecheck failed for " + expectedPath.getFileName() + ":\n" + output);
    }
}