package dev.maliks.ac.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class SpeedTrackerTest {

	private final UUID player = UUID.randomUUID();

	@Test
	void ignoresMovesBelowTheLimit() {
		SpeedTracker tracker = new SpeedTracker(0.9, 3);

		assertThat(tracker.check(player, 0.5, true)).isFalse();
		assertThat(tracker.check(player, 0.8, true)).isFalse();
		assertThat(tracker.streak(player)).isZero();
	}

	@Test
	void flagsAfterTheConfiguredStreak() {
		SpeedTracker tracker = new SpeedTracker(0.9, 3);

		assertThat(tracker.check(player, 1.2, true)).isFalse();
		assertThat(tracker.check(player, 1.2, true)).isFalse();
		assertThat(tracker.check(player, 1.2, true)).isTrue();
	}

	@Test
	void resetsTheStreakWhenAMoveIsSlow() {
		SpeedTracker tracker = new SpeedTracker(0.9, 2);

		assertThat(tracker.check(player, 1.2, true)).isFalse();
		assertThat(tracker.check(player, 0.4, true)).isFalse();
		assertThat(tracker.check(player, 1.2, true)).isFalse();
		assertThat(tracker.check(player, 1.2, true)).isTrue();
	}

	@Test
	void resetsTheStreakWhenTheMoveIsIneligible() {
		SpeedTracker tracker = new SpeedTracker(0.9, 2);

		assertThat(tracker.check(player, 1.2, true)).isFalse();
		assertThat(tracker.check(player, 1.2, false)).isFalse();
		assertThat(tracker.streak(player)).isZero();
	}

	@Test
	void forgetsAPlayer() {
		SpeedTracker tracker = new SpeedTracker(0.9, 5);

		tracker.check(player, 2.0, true);
		tracker.clear(player);

		assertThat(tracker.streak(player)).isZero();
	}
}
