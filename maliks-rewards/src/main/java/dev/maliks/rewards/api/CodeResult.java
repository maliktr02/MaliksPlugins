package dev.maliks.rewards.api;

/** Result of redeeming a code. */
public record CodeResult(CodeStatus status, String code) {
}
