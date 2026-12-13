package dev.maliks.opt.monitor;

/**
 * Rolling view of the server tick rate.
 *
 * <p>
 * The sampling task feeds one TPS snapshot and one tick-time value per second;
 * the monitor keeps the last {@code windowSize} tick times so the command can
 * show an average and a peak instead of a single noisy sample.
 */
public final class TickMonitor {

	private final double[] samples;
	private int next;
	private int filled;
	private double[] tps = {20.0, 20.0, 20.0};

	public TickMonitor(int windowSize) {
		this.samples = new double[Math.max(1, windowSize)];
	}

	/**
	 * Records one sample.
	 *
	 * @param tps
	 *            the 1/5/15 minute TPS values, or {@code null} to keep the previous
	 *            ones
	 * @param mspt
	 *            average tick time in milliseconds
	 */
	public synchronized void sample(double[] tps, double mspt) {
		if (tps != null && tps.length >= 3) {
			this.tps = new double[]{tps[0], tps[1], tps[2]};
		}
		samples[next] = Math.max(0.0, mspt);
		next = (next + 1) % samples.length;
		if (filled < samples.length) {
			filled++;
		}
	}

	/** TPS for the last 1, 5 and 15 minutes; always a fresh copy. */
	public synchronized double[] tps() {
		return tps.clone();
	}

	/** Most recent tick time in milliseconds, or zero before the first sample. */
	public synchronized double lastMspt() {
		return filled == 0 ? 0.0 : samples[(next - 1 + samples.length) % samples.length];
	}

	/**
	 * Average tick time over the current window, or zero before the first sample.
	 */
	public synchronized double averageMspt() {
		if (filled == 0) {
			return 0.0;
		}
		double sum = 0.0;
		for (int i = 0; i < samples.length; i++) {
			if (i < filled) {
				sum += samples[i];
			}
		}
		return sum / filled;
	}

	/** Highest tick time in the current window, or zero before the first sample. */
	public synchronized double peakMspt() {
		double peak = 0.0;
		for (int i = 0; i < filled; i++) {
			peak = Math.max(peak, samples[i]);
		}
		return peak;
	}

	/** Number of recorded samples, capped at the window size. */
	public synchronized int samples() {
		return filled;
	}

	/** Configured window size, in samples. */
	public int windowSize() {
		return samples.length;
	}
}
