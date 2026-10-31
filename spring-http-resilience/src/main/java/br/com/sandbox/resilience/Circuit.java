package br.com.sandbox.resilience;

import java.time.Duration;
import java.util.function.LongSupplier;

/** Um único probe em HALF_OPEN; falhas são contadas por chamada lógica. */
final class Circuit {
    enum State { CLOSED, OPEN, HALF_OPEN }
    private final long openNanos;
    private final LongSupplier clock;
    private State state = State.CLOSED;
    private int failures;
    private long openedAt;
    private boolean probe;
    private long generation;

    Circuit(Duration openDuration, LongSupplier clock) {
        if (openDuration.isNegative() || openDuration.isZero()) throw new IllegalArgumentException("open duration must be positive");
        this.openNanos = openDuration.toNanos();
        this.clock = clock;
    }
    synchronized long acquire() {
        if (state == State.OPEN && clock.getAsLong() - openedAt >= openNanos) {
            state = State.HALF_OPEN;
        }
        if (state == State.OPEN || (state == State.HALF_OPEN && probe)) return -1;
        if (state == State.HALF_OPEN) probe = true;
        return generation;
    }
    synchronized void success(long token) {
        if (token != generation) return;
        if (state == State.HALF_OPEN) { state = State.CLOSED; probe = false; generation++; }
        if (state == State.CLOSED) failures = 0;
    }
    synchronized void failure(long token) {
        if (token != generation) return;
        if (state == State.HALF_OPEN || (state == State.CLOSED && ++failures >= 2)) {
            state = State.OPEN;
            generation++;
            openedAt = clock.getAsLong();
            probe = false;
        }
    }
    synchronized State state() { return state; }
}
