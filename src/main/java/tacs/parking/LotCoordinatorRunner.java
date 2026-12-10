package tacs.parking;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Active-object OS thread wrapper for LotCoordinator.
 * Implements: SPEC.md Section 5.1, AGENTS.md Section 2
 */
public final class LotCoordinatorRunner implements Runnable {
    private final ArrayBlockingQueue<Message> inbox;
    private final Config config;
    private final Consumer<String> logSink;
    private final int initialFreeSpaces;
    private Consumer<Message> entrySink;
    private volatile boolean running;
    private Thread thread;

    public LotCoordinatorRunner(Config config, Consumer<String> logSink, int initialFreeSpaces) {
        this.inbox = new ArrayBlockingQueue<>(config.queueCapacity());
        this.config = config;
        this.logSink = logSink;
        this.initialFreeSpaces = initialFreeSpaces;
    }

    public void setEntrySink(Consumer<Message> entrySink) {
        this.entrySink = entrySink;
    }

    public void send(Message message) {
        try {
            boolean accepted = inbox.offer(message, 1, TimeUnit.SECONDS);
            if (!accepted) {
                logSink.accept("LotCoordinator inbox queue full; dropped: " + message);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logSink.accept("LotCoordinator send interrupted; dropped: " + message);
        }
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this, "LotCoordinator-Thread");
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            try {
                thread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void run() {
        LotCoordinatorLogic.State state = new LotCoordinatorLogic.State(initialFreeSpaces, config.capacity());
        while (running) {
            try {
                Message msg = inbox.poll(50, TimeUnit.MILLISECONDS);
                if (msg == null) {
                    continue;
                }
                logSink.accept(msg.toLogString());
                LotCoordinatorLogic.DecisionResult result = LotCoordinatorLogic.step(state, msg);
                state = result.nextState();
                for (Action action : result.actions()) {
                    switch (action) {
                        case Action.SendToEntry send -> {
                            if (entrySink != null) {
                                entrySink.accept(send.message());
                            }
                        }
                        case Action.LogEvent ev -> logSink.accept(ev.text());
                        default -> throw new IllegalStateException("Unexpected action for LotCoordinator: " + action);
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}