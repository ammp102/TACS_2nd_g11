package tacs.parking;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe event logger producing tracecheck-compatible lines ("<event> # <ms> ms").
 * Implements: SPEC.md Section 4, tracecheck.py format
 */
public final class EventLogger {
    private final long startNanos;
    private final List<String> entries = new ArrayList<>();

    public EventLogger() {
        this.startNanos = System.nanoTime();
    }

    public synchronized void log(String eventText) {
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
        entries.add(eventText + " # " + elapsedMs + " ms");
    }

    public synchronized List<String> getEntries() {
        return List.copyOf(entries);
    }

    public synchronized void writeToFile(Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(path, entries, StandardCharsets.UTF_8);
    }
}