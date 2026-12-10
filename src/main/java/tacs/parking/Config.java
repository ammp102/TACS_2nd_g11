package tacs.parking;

import java.time.Duration;

/**
 * Startup configuration and timing bounds.
 * Implements: SPEC.md Section 3, TEST.md Section 3
 */
public record Config(
        int capacity,
        int queueCapacity,
        Duration entryDecisionLimit,
        Duration exitOpenLimit,
        Duration barrierTimeout,
        Duration passageTimeout,
        Duration alarmLimit
) {
    public static Config defaultUnscaled() {
        return new Config(
                2,
                32,
                Duration.ofMillis(2000),
                Duration.ofMillis(2000),
                Duration.ofMillis(3000),
                Duration.ofMillis(5000),
                Duration.ofMillis(1000)
        );
    }

    public static Config defaultScaled10x() {
        return new Config(
                2,
                32,
                Duration.ofMillis(200),
                Duration.ofMillis(200),
                Duration.ofMillis(300),
                Duration.ofMillis(500),
                Duration.ofMillis(100)
        );
    }
}