package dev.maliks.rewards.config;

import java.time.Instant;

/**
 * A redeem code.
 *
 * @param code
 *            normalised upper-case code
 * @param maxUses
 *            global usage cap; {@code 0} or less means unlimited
 * @param expiresAt
 *            expiry instant, or {@code null} for never
 * @param permission
 *            optional permission node, empty for everyone
 * @param grant
 *            what is handed out
 */
public record CodeDefinition(String code, int maxUses, Instant expiresAt, String permission, Grant grant) {

	public CodeDefinition {
		permission = permission == null ? "" : permission.trim();
	}

	public boolean unlimited() {
		return maxUses <= 0;
	}

	public boolean expired(Instant now) {
		return expiresAt != null && !now.isBefore(expiresAt);
	}
}
