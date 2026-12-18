package dev.maliks.mail.config;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}; every value is clamped to a usable
 * range so a typo degrades the module instead of breaking it.
 */
public final class MailSettings {

	private static final int MIN_BODY_LENGTH = 10;
	private static final int MAX_BODY_LENGTH = 1000;
	private static final int MIN_PAGE_SIZE = 1;
	private static final int MAX_PAGE_SIZE = 50;

	private final int maxBodyLength;
	private final int pageSize;
	private final boolean notifyOnJoin;

	private MailSettings(int maxBodyLength, int pageSize, boolean notifyOnJoin) {
		this.maxBodyLength = maxBodyLength;
		this.pageSize = pageSize;
		this.notifyOnJoin = notifyOnJoin;
	}

	/** Reads, validates and clamps the module configuration. */
	public static MailSettings load(ConfigurationSection config) {
		int maxBody = clamp(config.getInt("max-body-length", 256), MIN_BODY_LENGTH, MAX_BODY_LENGTH);
		int pageSize = clamp(config.getInt("page-size", 8), MIN_PAGE_SIZE, MAX_PAGE_SIZE);
		boolean notify = config.getBoolean("notify-on-join", true);
		return new MailSettings(maxBody, pageSize, notify);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	public int maxBodyLength() {
		return maxBodyLength;
	}

	public int pageSize() {
		return pageSize;
	}

	public boolean notifyOnJoin() {
		return notifyOnJoin;
	}
}
