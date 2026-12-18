package dev.maliks.auction.config;

import java.util.Locale;
import java.util.OptionalLong;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}; every value is clamped to a usable
 * range so a typo degrades the module instead of breaking it.
 */
public final class AuctionSettings {

	private static final long MIN_DURATION = 1;
	private static final long MAX_DURATION = 10_080;
	private static final double MIN_INCREMENT = 0.01;
	private static final double MAX_INCREMENT = 0.50;
	private static final double MAX_TAX = 0.50;
	private static final int MIN_SWEEP = 5;
	private static final int MAX_SWEEP = 600;
	private static final int MAX_LISTINGS = 100;

	private final long maxDurationMinutes;
	private final long minDurationMinutes;
	private final double bidIncrement;
	private final double taxRate;
	private final int listingLimit;
	private final int sweepSeconds;
	private final boolean notifyOnJoin;

	private AuctionSettings(long maxDurationMinutes, long minDurationMinutes, double bidIncrement, double taxRate,
			int listingLimit, int sweepSeconds, boolean notifyOnJoin) {
		this.maxDurationMinutes = maxDurationMinutes;
		this.minDurationMinutes = minDurationMinutes;
		this.bidIncrement = bidIncrement;
		this.taxRate = taxRate;
		this.listingLimit = listingLimit;
		this.sweepSeconds = sweepSeconds;
		this.notifyOnJoin = notifyOnJoin;
	}

	/** Reads, validates and clamps the module configuration. */
	public static AuctionSettings load(ConfigurationSection config) {
		long maxDuration = clamp(config.getLong("max-duration-minutes", 1_0080), MIN_DURATION, MAX_DURATION);
		long minDuration = clamp(config.getLong("min-duration-minutes", 10), MIN_DURATION, maxDuration);
		double increment = clamp(config.getDouble("bid-increment", 0.10), MIN_INCREMENT, MAX_INCREMENT);
		double tax = clamp(config.getDouble("tax-rate", 0.05), 0.0, MAX_TAX);
		int limit = clamp(config.getInt("listing-limit", 10), 0, MAX_LISTINGS);
		int sweep = clamp(config.getInt("sweep-seconds", 30), MIN_SWEEP, MAX_SWEEP);
		boolean notify = config.getBoolean("notify-on-join", true);
		return new AuctionSettings(maxDuration, minDuration, increment, tax, limit, sweep, notify);
	}

	private static long clamp(long value, long min, long max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	/**
	 * Parses a duration like {@code 30m}, {@code 2h} or {@code 3d} into minutes. A
	 * bare number is read as minutes.
	 */
	public static OptionalLong parseDuration(String text) {
		String value = text.trim().toLowerCase(Locale.ROOT);
		long multiplier = 1;
		if (!value.isEmpty()) {
			char last = value.charAt(value.length() - 1);
			if (last == 'm' || last == 'h' || last == 'd') {
				multiplier = last == 'm' ? 1 : last == 'h' ? 60 : 1_440;
				value = value.substring(0, value.length() - 1);
			}
		}
		try {
			long amount = Long.parseLong(value);
			return amount > 0 ? OptionalLong.of(amount * multiplier) : OptionalLong.empty();
		} catch (NumberFormatException ignored) {
			return OptionalLong.empty();
		}
	}

	/** Clamps a requested duration into the configured auction window. */
	public long clampDuration(long minutes) {
		return clamp(minutes, minDurationMinutes, maxDurationMinutes);
	}

	public long maxDurationMinutes() {
		return maxDurationMinutes;
	}

	public long minDurationMinutes() {
		return minDurationMinutes;
	}

	public double bidIncrement() {
		return bidIncrement;
	}

	public double taxRate() {
		return taxRate;
	}

	public int listingLimit() {
		return listingLimit;
	}

	public int sweepSeconds() {
		return sweepSeconds;
	}

	public boolean notifyOnJoin() {
		return notifyOnJoin;
	}
}
