package dev.maliks.ac.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuraTrackerTest {

	private final UUID player = UUID.randomUUID();

	@Test
	void countsDistinctTargets() {
		AuraTracker tracker = new AuraTracker();

		assertThat(tracker.record(player, 10, 1_000, 400)).isEqualTo(1);
		assertThat(tracker.record(player, 11, 1_100, 400)).isEqualTo(2);
		assertThat(tracker.record(player, 12, 1_200, 400)).isEqualTo(3);
	}

	@Test
	void repeatedTargetsCountOnce() {
		AuraTracker tracker = new AuraTracker();

		tracker.record(player, 10, 1_000, 400);
		tracker.record(player, 10, 1_100, 400);

		assertThat(tracker.targets(player, 1_100, 400)).isEqualTo(1);
	}

	@Test
	void forgetsTargetsOutsideTheWindow() {
		AuraTracker tracker = new AuraTracker();

		tracker.record(player, 10, 1_000, 400);
		tracker.record(player, 11, 1_100, 400);

		assertThat(tracker.targets(player, 1_600, 400)).isZero();
		assertThat(tracker.record(player, 12, 1_600, 400)).isEqualTo(1);
	}

	@Test
	void clearsOnePlayerAndEverything() {
		AuraTracker tracker = new AuraTracker();
		UUID other = UUID.randomUUID();
		tracker.record(player, 10, 1_000, 400);
		tracker.record(other, 10, 1_000, 400);

		tracker.clear(player);
		assertThat(tracker.targets(player, 1_000, 400)).isZero();
		assertThat(tracker.targets(other, 1_000, 400)).isEqualTo(1);

		tracker.clearAll();
		assertThat(tracker.targets(other, 1_000, 400)).isZero();
	}
}
