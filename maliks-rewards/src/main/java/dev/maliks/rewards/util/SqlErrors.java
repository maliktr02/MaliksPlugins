package dev.maliks.rewards.util;

import java.sql.SQLException;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/** Small helpers for classifying JDBC failures across dialects. */
public final class SqlErrors {

	private SqlErrors() {
	}

	public static Throwable unwrap(Throwable failure) {
		Throwable current = failure;
		while ((current instanceof CompletionException || current instanceof ExecutionException)
				&& current.getCause() != null) {
			current = current.getCause();
		}
		return current;
	}

	public static CompletionException wrap(Throwable failure) {
		return failure instanceof CompletionException completion ? completion : new CompletionException(failure);
	}

	public static boolean isUniqueViolation(Throwable failure) {
		Throwable current = failure;
		int guard = 0;
		while (current != null && guard++ < 16) {
			if (current instanceof SQLException sql) {
				String state = sql.getSQLState();
				if (state != null && state.startsWith("23")) {
					return true;
				}
				String message = sql.getMessage();
				if (message != null) {
					String lower = message.toLowerCase(Locale.ROOT);
					if (lower.contains("unique") || lower.contains("duplicate")
							|| lower.contains("constraint failed")) {
						return true;
					}
				}
			}
			current = current.getCause();
		}
		return false;
	}
}
