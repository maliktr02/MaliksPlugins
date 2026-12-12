package dev.maliks.eco.api;

/** Bir ekonomi işleminin başarısızlık nedeni. */
public enum FailureReason {
	INSUFFICIENT_FUNDS, SELF_TRANSFER, INVALID_AMOUNT, LIMIT_EXCEEDED, DUPLICATE_OPERATION, STORAGE_ERROR
}
