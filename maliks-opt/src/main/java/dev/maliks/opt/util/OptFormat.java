package dev.maliks.opt.util;

import java.util.Locale;

/** Formatting helpers shared by the commands and the service. */
public final class OptFormat {

	private OptFormat() {
	}

	/** Formats the three TPS values as {@code 20.00 / 19.98 / 19.90}. */
	public static String tps(double[] tps) {
		if (tps == null || tps.length < 3) {
			return "n/a";
		}
		return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", tps[0], tps[1], tps[2]);
	}

	/** Formats milliseconds with two decimals. */
	public static String mspt(double value) {
		return String.format(Locale.ROOT, "%.2f ms", Math.max(0.0, value));
	}

	/** Formats a number with thousands separators, e.g. {@code 12,345}. */
	public static String count(long value) {
		return String.format(Locale.US, "%,d", value);
	}

	/**
	 * Packs a block position into a single long, mirroring Minecraft's encoding.
	 */
	public static long blockKey(int x, int y, int z) {
		return ((long) (x & 0x3FFFFFF) << 38) | ((long) (y & 0xFFF) << 26) | (z & 0x3FFFFFF);
	}
}
