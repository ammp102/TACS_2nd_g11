package tacs.parking;

import java.time.Duration;
import java.util.Iterator;
import java.util.PriorityQueue;
import java.util.function.Consumer;

/**
 * External timer service running on a single dedicated OS thread.
 * Posts timeout messages back into the owning component's inbox queue when expired.
 * Implements: SPEC.md Section 5.6 (D1)
 */
public final class TimerService implements Runnable {

    private record ScheduledTimer(
            long timerId,
            long deadlineNanos,
            Consumer<Message> targetSink,
            Message expiredMessage
    ) implements Comparable<ScheduledTimer> {
        @Override
        public int compareTo(ScheduledTimer other) {
            return Long.compare(this.deadlineNanos, other.deadlineNanos);
        }
    }

    private final PriorityQueue<ScheduledTimer> queue = new PriorityQueue<>();
    private final Object lock = new Object();
    private volatile boolean running;
    private Thread thread;

    public void start() {
        synchronized (lock) {
            if (running) {
                return;
            }
            running = true;
            thread = new Thread(this, "TimerService-Thread");
            thread.start();
        }
    }

    public void stop() {
        Thread toJoin;
        synchronized (lock) {
            running = false;
            lock.notifyAll();
            toJoin = thread;
        }
        if (toJoin != null) {
            toJoin.interrupt();
            try {
                toJoin.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public void schedule(long timerId, Duration delay, Consumer<Message> targetSink, Message expiredMessage) {
        long deadline = System.nanoTime() + delay.toNanos();
        synchronized (lock) {
            queue.add(new ScheduledTimer(timerId, deadline, targetSink, expiredMessage));
            lock.notifyAll();
        }
    }

    public void cancel(long timerId) {
        synchronized (lock) {
            Iterator<ScheduledTimer> it = queue.iterator();
            while (it.hasNext()) {
                if (it.next().timerId() == timerId) {
                    it.remove();
                    break;
                }
            }
            lock.notifyAll();
        }
    }

    @Override
    public void run() {
        while (running) {
            ScheduledTimer ready = null;
            synchronized (lock) {
                while (running && queue.isEmpty()) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
                if (!running) {
                    return;
                }
                ScheduledTimer next = queue.peek();
                long now = System.nanoTime();
                long remainingNanos = next.deadlineNanos() - now;
                if (remainingNanos <= 0) {
                    ready = queue.poll();
                } else {
                    long millis = remainingNanos / 1_000_000L;
                    int nanos = (int) (remainingNanos % 1_000_000L);
                    try {
                        lock.wait(millis, nanos);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            if (ready != null && running) {
                ready.targetSink().accept(ready.expiredMessage());
            }
        }
    }
}