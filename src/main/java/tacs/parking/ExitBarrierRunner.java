package tacs.parking;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Active-object OS thread wrapper for ExitBarrier.
 * Implements: SPEC.md Section 5.1, AGENTS.md Section 2
 */
public final class ExitBarrierRunner implements Runnable {
    private final ArrayBlockingQueue<Message> inbox;
    private final Config config;
    private final Consumer<String> logSink;
    private final TimerService timerService;
    private final Consumer<Action> actuatorSink;
    private Consumer<Message> coordinatorSink;
    private volatile boolean running;
    private Thread thread;

    public ExitBarrierRunner(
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
                logSink.accept("ExitBarrier inbox queue full; dropped: " + message);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logSink.accept("ExitBarrier send interrupted; dropped: " + message);
        }
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this, "ExitBarrier-Thread");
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
        ExitBarrierLogic.State state = ExitBarrierLogic.State.initial();
        while (running) {
            try {
                Message msg = inbox.poll(50, TimeUnit.MILLISECONDS);
                if (msg == null) {
                    continue;
                }
                logSink.accept(msg.toLogString());
                ExitBarrierLogic.DecisionResult result = ExitBarrierLogic.step(state, msg);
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
            case Action.ExitBarrierCmd cmd -> {
                logSink.accept(cmd.toLogString());
                actuatorSink.accept(cmd);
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
            default -> throw new IllegalStateException("Unexpected action for ExitBarrier: " + action);
        }
    }
}