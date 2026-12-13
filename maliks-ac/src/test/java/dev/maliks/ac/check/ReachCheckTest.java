package dev.maliks.ac.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

class ReachCheckTest {

	private final BoundingBox box = new BoundingBox(0, 0, 0, 1, 2, 1);

	@Test
	void measuresTheDistanceToTheClosestBoxPoint() {
		assertThat(ReachCheck.distance(0.5, 1.0, 3.0, box)).isCloseTo(2.0, within(1e-9));
		assertThat(ReachCheck.distance(2.0, 1.0, 0.5, box)).isCloseTo(1.0, within(1e-9));
		assertThat(ReachCheck.distance(0.5, 1.0, 0.5, box)).isZero();
	}

	@Test
	void measuresFromAboveTheBox() {
		assertThat(ReachCheck.distance(0.5, 4.0, 0.5, box)).isCloseTo(2.0, within(1e-9));
	}

	@Test
	void grantsPingToleranceUpToTheCap() {
		assertThat(ReachCheck.pingTolerance(50, 0.002, 0.6)).isCloseTo(0.1, within(1e-9));
		assertThat(ReachCheck.pingTolerance(1_000, 0.002, 0.6)).isCloseTo(0.6, within(1e-9));
	}

	@Test
	void neverReturnsANegativeTolerance() {
		assertThat(ReachCheck.pingTolerance(-20, 0.002, 0.6)).isZero();
		assertThat(ReachCheck.pingTolerance(20, -1, 0.6)).isZero();
	}
}
