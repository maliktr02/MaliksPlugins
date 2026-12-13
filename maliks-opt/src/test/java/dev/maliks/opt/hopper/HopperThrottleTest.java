package dev.maliks.opt.hopper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class HopperThrottleTest {

	private static final UUID WORLD = UUID.randomUUID();

	@Test
	void allowsOneTransferPerInterval() {
		HopperThrottle throttle = new HopperThrottle(8);

		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		assertThat(throttle.allow(WORLD, 1L, 4L)).isFalse();
		assertThat(throttle.allow(WORLD, 1L, 7L)).isFalse();
		assertThat(throttle.allow(WORLD, 1L, 8L)).isTrue();
		assertThat(throttle.tracked()).isEqualTo(1);
	}

	@Test
	void tracksEveryHopperSeparately() {
		HopperThrottle throttle = new HopperThrottle(10);

		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		assertThat(throttle.allow(WORLD, 2L, 0L)).isTrue();
		assertThat(throttle.allow(WORLD, 1L, 2L)).isFalse();
		assertThat(throttle.allow(WORLD, 2L, 5L)).isFalse();
		assertThat(throttle.allow(WORLD, 2L, 10L)).isTrue();
	}

	@Test
	void separatesWorldsWithTheSameCoordinates() {
		HopperThrottle throttle = new HopperThrottle(10);

		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		assertThat(throttle.allow(UUID.randomUUID(), 1L, 1L)).isTrue();
	}

	@Test
	void intervalZeroDisablesTheThrottle() {
		HopperThrottle throttle = new HopperThrottle(0);

		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		assertThat(throttle.tracked()).isZero();
	}

	@Test
	void changingTheIntervalKeepsTheRecordedTransfers() {
		HopperThrottle throttle = new HopperThrottle(8);

		assertThat(throttle.allow(WORLD, 1L, 0L)).isTrue();
		throttle.intervalTicks(20);
		assertThat(throttle.allow(WORLD, 1L, 10L)).isFalse();
		assertThat(throttle.allow(WORLD, 1L, 20L)).isTrue();
	}

	@Test
	void clearForgetsEverything() {
		HopperThrottle throttle = new HopperThrottle(20);

		throttle.allow(WORLD, 1L, 0L);
		assertThat(throttle.tracked()).isEqualTo(1);
		throttle.clear();

		assertThat(throttle.tracked()).isZero();
		assertThat(throttle.allow(WORLD, 1L, 1L)).isTrue();
	}
}
