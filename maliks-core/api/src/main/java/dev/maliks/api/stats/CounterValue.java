package dev.maliks.api.stats;

/**
 * A counter id with its value in one window, used for player overview pages.
 */
public record CounterValue(String counter, long value) {
}
