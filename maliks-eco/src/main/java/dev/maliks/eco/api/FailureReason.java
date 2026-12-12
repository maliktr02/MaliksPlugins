package dev.maliks.eco.api;

/** Reason a balance operation failed. */
public enum FailureReason {
	INSUFFICIENT_FUNDS, SELF_TRANSFER, INVALID_AMOUNT, LIMIT_EXCEEDED, DUPLICATE_OPERATION, STORAGE_ERROR
}
