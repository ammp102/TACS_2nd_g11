package tacs.parking;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Top-level parking lot controller wiring EntryBarrier, ExitBarrier, LotCoordinator, and TimerService.
 * Implements: SPEC.md Section 5.1, AGENTS.md Section 2
 */
public final class ParkingLotController {
    private final EventLogger logger;
    private final List<TimerService> timerServices;
    private final EntryBarrierRunner entryRunner;
    private final ExitBarrierRunner exitRunner;
    private final LotCoordinatorRunner coordinatorRunner;

    public ParkingLotController(Config config, Consumer<Action> actuatorSink) {
        this(config, config.capacity(), actuatorSink);
    }

    public ParkingLotController(Config config, int initialFreeSpaces, Consumer<Action> actuatorSink) {
        this.logger = new EventLogger();
        TimerService entryTimerService = new TimerService();
        TimerService exitTimerService = new TimerService();
        this.timerServices = List.of(entryTimerService, exitTimerService);
        this.entryRunner = new EntryBarrierRunner(config, logger::log, entryTimerService, actuatorSink);
        this.exitRunner = new ExitBarrierRunner(config, logger::log, exitTimerService, actuatorSink);
        this.coordinatorRunner = new LotCoordinatorRunner(config, logger::log, initialFreeSpaces);

        this.entryRunner.setCoordinatorSink(coordinatorRunner::send);
        this.exitRunner.setCoordinatorSink(coordinatorRunner::send);
        this.coordinatorRunner.setEntrySink(entryRunner::send);
    }

    public void start() {
        for (TimerService ts : timerServices) {
            ts.start();
        }
        coordinatorRunner.start();
        entryRunner.start();
        exitRunner.start();
    }

    public void stop() {
        entryRunner.stop();
        exitRunner.stop();
        coordinatorRunner.stop();
        for (TimerService ts : timerServices) {
            ts.stop();
        }
    }

    public void sendToEntry(Message msg) {
        entryRunner.send(msg);
    }

    public void sendToExit(Message msg) {
        exitRunner.send(msg);
    }

    public List<String> getLogEntries() {
        return logger.getEntries();
    }

    public void writeLogToFile(Path path) throws IOException {
        logger.writeToFile(path);
    }
}