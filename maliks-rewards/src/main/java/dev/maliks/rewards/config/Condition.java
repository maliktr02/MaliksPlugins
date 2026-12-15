package dev.maliks.rewards.config;

/**
 * One requirement of a condition-based reward.
 *
 * @param type
 *            {@code permission}, {@code playtime-minutes} or
 *            {@code balance-min}
 * @param value
 *            permission node, minute count or money amount
 */
public record Condition(String type, String value) {
}
