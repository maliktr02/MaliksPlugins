package dev.maliks.ac.check;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.api.Violation;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ViolationManagerTest {

	private final UUID player = UUID.randomUUID();

	@Test
	void incrementsTheLevelWithinTheDecayWindow() {
		ViolationManager manager = new ViolationManager();

		assertThat(manager.record(player, "Alex", CheckType.REACH, "4.2", 1_000, 60)).isEqualTo(1);
		assertThat(manager.record(player, "Alex", CheckType.REACH, "4.3", 2_000, 60)).isEqualTo(2);
		assertThat(manager.level(player, CheckType.REACH, 2_000, 60)).isEqualTo(2);
	}

	@Test
	void restartsAfterTheDecayWindow() {
		ViolationManager manager = new ViolationManager();

		manager.record(player, "Alex", CheckType.SPEED, "1.2", 1_000, 60);

		assertThat(manager.level(player, CheckType.SPEED, 62_000, 60)).isZero();
		assertThat(manager.record(player, "Alex", CheckType.SPEED, "1.3", 62_000, 60)).isEqualTo(1);
	}

	@Test
	void keepsChecksIndependent() {
		ViolationManager manager = new ViolationManager();

		manager.record(player, "Alex", CheckType.REACH, "4.2", 1_000, 60);

		assertThat(manager.level(player, CheckType.KILLAURA, 1_000, 60)).isZero();
	}

	@Test
	void returnsRecentViolationsNewestFirst() {
		ViolationManager manager = new ViolationManager();
		manager.record(player, "Alex", CheckType.REACH, "first", 1_000, 60);
		manager.record(player, "Alex", CheckType.SPEED, "second", 2_000, 60);

		List<Violation> recent = manager.recent(player, 5);

		assertThat(recent).extracting(Violation::detail).containsExactly("second", "first");
	}

	@Test
	void resetForgetsLevelsAndHistory() {
		ViolationManager manager = new ViolationManager();
		manager.record(player, "Alex", CheckType.REACH, "4.2", 1_000, 60);

		manager.reset(player);

		assertThat(manager.level(player, CheckType.REACH, 1_000, 60)).isZero();
		assertThat(manager.recent(player, 5)).isEmpty();
	}
}
