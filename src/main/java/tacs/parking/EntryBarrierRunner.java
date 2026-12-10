package tacs.parking;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Active-object OS thread wrapper for EntryBarrier.
 * Implements: SPEC.md Section 5.1, AGENTS.md Section 2
 */
public final class EntryBarrierRunner implements Runnable {
    private final ArrayBlockingQueue<Message> inbox;
    private final Config config;
    private final Consumer<String> logSink;
    private final TimerService timerService;
    private final Consumer<Action> actuatorSink;
    private Consumer<Message> coordinatorSink;
    private volatile boolean running;
    private Thread thread;

    public EntryBarrierRunner(
            Config config,
            Consumer<String> logSink,
            TimerService timerService,
            Consumer<Action> actuatorSink
    ) {
        this.inbox = new ArrayBlockingQueue<>(config.queueCapacity());
        this.config = config;
        this.logSink = logSink;
        this.timerService = timerService;
        this.actuatorSink = actuatorSink;
    }

    public void setCoordinatorSink(Consumer<Message> coordinatorSink) {
        this.coordinatorSink = coordinatorSink;
    }

    public void send(Message message) {
        try {
            boolean accepted = inbox.offer(message, 1, TimeUnit.SECONDS);
            if (!accepted) {
                logSink.accept("EntryBarrier inbox queue full; dropped: " + message);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logSink.accept("EntryBarrier send interrupted; dropped: " + message);
        }
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this, "EntryBarrier-Thread");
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
        EntryBarrierLogic.State state = EntryBarrierLogic.State.initial();
        while (running) {
            try {
                Message msg = inbox.poll(50, TimeUnit.MILLISECONDS);
                if (msg == null) {
                    continue;
                }
                logSink.accept(msg.toLogString());
                EntryBarrierLogic.DecisionResult result = EntryBarrierLogic.step(state, msg);
                state = result.nextState();
                for (Action action : result.actions()) {
                    executeAction(action);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void executeAction(Action action) {
        switch (action) {
            case Action.EntryBarrierCmd cmd -> {
                logSink.accept(cmd.toLogString());
                actuatorSink.accept(cmd);
            }
            case Action.EntryDisplayCmd disp -> {
                logSink.accept(disp.toLogString());
                actuatorSink.accept(disp);
            }
            case Action.AlarmCmd alarm -> {
                logSink.accept(alarm.toLogString());
                actuatorSink.accept(alarm);
            }
            case Action.SendToCoordinator send -> {
                if (coordinatorSink != null) {
                    coordinatorSink.accept(send.message());
                }
            }
            case Action.StartBarrierTimer t -> timerService.schedule(
                    t.timerId(),
                    config.barrierTimeout(),
                    this::send,
                    new Message.BarrierTimerExpired(t.timerId())
            );
            case Action.CancelBarrierTimer t -> timerService.cancel(t.timerId());
            case Action.StartPassageTimer t -> timerService.schedule(
                    t.timerId(),
                    config.passageTimeout(),
                    this::send,
                    new Message.PassageTimerExpired(t.timerId())
            );
            case Action.CancelPassageTimer t -> timerService.cancel(t.timerId());
            case Action.LogEvent ev -> logSink.accept(ev.text());
            default -> throw new IllegalStateException("Unexpected action for EntryBarrier: " + action);
        }
    }
}