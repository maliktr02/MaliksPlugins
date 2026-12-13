package dev.maliks.ac.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClickTrackerTest {

	private final UUID player = UUID.randomUUID();

	@Test
	void countsAttacksInsideTheWindow() {
		ClickTracker tracker = new ClickTracker();

		assertThat(tracker.record(player, 1_000, 1_000)).isEqualTo(1);
		assertThat(tracker.record(player, 1_200, 1_000)).isEqualTo(2);
		assertThat(tracker.record(player, 1_500, 1_000)).isEqualTo(3);
	}

	@Test
	void dropsAttacksThatLeftTheWindow() {
		ClickTracker tracker = new ClickTracker();

		tracker.record(player, 1_000, 1_000);
		tracker.record(player, 1_500, 1_000);

		assertThat(tracker.record(player, 2_100, 1_000)).isEqualTo(2);
		assertThat(tracker.clicks(player, 2_100, 1_000)).isEqualTo(2);
	}

	@Test
	void keepsPlayersIndependent() {
		ClickTracker tracker = new ClickTracker();
		UUID other = UUID.randomUUID();

		tracker.record(player, 1_000, 1_000);
		tracker.record(player, 1_100, 1_000);

		assertThat(tracker.clicks(other, 1_100, 1_000)).isZero();
	}

	@Test
	void clearsOnePlayerAndEverything() {
		ClickTracker tracker = new ClickTracker();
		UUID other = UUID.randomUUID();
		tracker.record(player, 1_000, 1_000);
		tracker.record(other, 1_000, 1_000);

		tracker.clear(player);
		assertThat(tracker.clicks(player, 1_000, 1_000)).isZero();
		assertThat(tracker.clicks(other, 1_000, 1_000)).isEqualTo(1);

		tracker.clearAll();
		assertThat(tracker.clicks(other, 1_000, 1_000)).isZero();
	}
}
