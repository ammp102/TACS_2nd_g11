package tacs.parking;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Scenario test runner integrating fake hardware and tracecheck.py.
 * Verifies: TEST.md Section 2 & 3
 */
class ScenarioTest {

    private static final Pattern INPUT_LINE = Pattern.compile("^@(\\d+)ms\\s+(\\S+)$");
    private static final int SCALE_FACTOR = 10;
    private static final long BARRIER_TRAVEL_MS = 50L; // 500ms unscaled at 10x

    private record TimedInput(long scaledDelayMs, String eventName) {}

    @Test
    void testS1MainPath() throws Exception {
        // Verifies: S1, J1, J2, P1, P2, P3, P4
        runScenario("S1_main_path");
    }

    @Test
    void testS2LotFullRecovery() throws Exception {
        // Verifies: S2, A1, A3, P1, P2, P3, P4
        runScenario("S2_lot_full_recovery");
    }

    private void runScenario(String scenarioName) throws Exception {
        Path inputPath = Path.of("scenarios", scenarioName + ".input");
        Path expectedPath = Path.of("scenarios", scenarioName + ".expected");
        Path actualPath = Path.of("target", "actual-logs", scenarioName + ".actual");

        List<TimedInput> inputs = parseInputs(inputPath);
        Config config = Config.defaultScaled10x();

        final ParkingLotController[] holder = new ParkingLotController[1];
        ParkingLotController controller = new ParkingLotController(config, action -> {
            ParkingLotController ctrl = holder[0];
            if (ctrl == null) {
                return;
            }
            if (action instanceof Action.EntryBarrierCmd cmd) {
                scheduleFakeHardware(() -> {
                    if (cmd.direction() == Action.BarrierDirection.OPEN) {
                        ctrl.sendToEntry(new Message.EntryBarrierOpened());
                    } else {
                        ctrl.sendToEntry(new Message.EntryBarrierClosed());
                    }
                });
            } else if (action instanceof Action.ExitBarrierCmd cmd) {
                scheduleFakeHardware(() -> {
                    if (cmd.direction() == Action.BarrierDirection.OPEN) {
                        ctrl.sendToExit(new Message.ExitBarrierOpened());
                    } else {
                        ctrl.sendToExit(new Message.ExitBarrierClosed());
                    }
                });
            }
        });
        holder[0] = controller;

        controller.start();
        try {
            long startNanos = System.nanoTime();
            for (TimedInput input : inputs) {
                long targetNanos = startNanos + input.scaledDelayMs() * 1_000_000L;
                long waitMs = (targetNanos - System.nanoTime()) / 1_000_000L;
                if (waitMs > 0) {
                    Thread.sleep(waitMs);
                }
                dispatchInput(controller, input.eventName());
            }
            // Allow trailing barrier close & coordinator messages to settle
            Thread.sleep(200);
        } finally {
            controller.stop();
        }

        controller.getLogger().writeToFile(actualPath);
        runTracecheck(expectedPath, actualPath);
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
        hwThread.start();
    }

    private List<TimedInput> parseInputs(Path inputPath) throws IOException {
        List<TimedInput> result = new ArrayList<>();
        for (String raw : Files.readAllLines(inputPath, StandardCharsets.UTF_8)) {
            String line = raw.split("#", 2)[0].trim();
            if (line.isEmpty()) {
                continue;
            }
            Matcher m = INPUT_LINE.matcher(line);
            if (!m.matches()) {
                throw new IllegalArgumentException("Invalid input line in " + inputPath + ": " + raw);
            }
            long unscaledMs = Long.parseLong(m.group(1));
            result.add(new TimedInput(unscaledMs / SCALE_FACTOR, m.group(2)));
        }
        result.sort(Comparator.comparingLong(TimedInput::scaledDelayMs));
        return result;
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
        String pythonCmd = System.getProperty("os.name").toLowerCase().contains("win") ? "python" : "python3";
        ProcessBuilder pb = new ProcessBuilder(
                pythonCmd,
                Path.of("tracecheck", "tracecheck.py").toString(),
                expectedPath.toString(),
                actualPath.toString()
        );
        pb.inheritIO();
        Process process = pb.start();
        int exitCode = process.waitFor();
        assertEquals(0, exitCode, "tracecheck failed for " + expectedPath.getFileName());
    }
}