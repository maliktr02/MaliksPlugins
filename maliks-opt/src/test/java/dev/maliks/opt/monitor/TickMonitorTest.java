package dev.maliks.opt.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TickMonitorTest {

	@Test
	void reportsNothingBeforeTheFirstSample() {
		TickMonitor monitor = new TickMonitor(5);

		assertThat(monitor.samples()).isZero();
		assertThat(monitor.averageMspt()).isZero();
		assertThat(monitor.peakMspt()).isZero();
		assertThat(monitor.lastMspt()).isZero();
		assertThat(monitor.tps()).containsExactly(20.0, 20.0, 20.0);
	}

	@Test
	void averagesAndPeaksWithinTheWindow() {
		TickMonitor monitor = new TickMonitor(3);

		monitor.sample(new double[]{19.5, 20.0, 20.0}, 10.0);
		monitor.sample(new double[]{18.0, 19.0, 19.5}, 30.0);

		assertThat(monitor.tps()).containsExactly(18.0, 19.0, 19.5);
		assertThat(monitor.averageMspt()).isEqualTo(20.0);
		assertThat(monitor.peakMspt()).isEqualTo(30.0);
		assertThat(monitor.lastMspt()).isEqualTo(30.0);
		assertThat(monitor.samples()).isEqualTo(2);
	}

	@Test
	void slidesTheWindow() {
		TickMonitor monitor = new TickMonitor(2);

		monitor.sample(null, 10.0);
		monitor.sample(null, 20.0);
		monitor.sample(null, 50.0);

		assertThat(monitor.averageMspt()).isEqualTo(35.0);
		assertThat(monitor.peakMspt()).isEqualTo(50.0);
		assertThat(monitor.samples()).isEqualTo(2);
	}

	@Test
	void keepsTpsWhenTheSampleIsMissing() {
		TickMonitor monitor = new TickMonitor(2);

		monitor.sample(new double[]{17.0, 18.0, 19.0}, 5.0);
		monitor.sample(null, 6.0);

		assertThat(monitor.tps()).containsExactly(17.0, 18.0, 19.0);
	}

	@Test
	void ignoresNegativeTickTimes() {
		TickMonitor monitor = new TickMonitor(2);

		monitor.sample(null, -5.0);

		assertThat(monitor.averageMspt()).isZero();
	}
}
