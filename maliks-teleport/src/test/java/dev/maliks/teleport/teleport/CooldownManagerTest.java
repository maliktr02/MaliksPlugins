package dev.maliks.teleport.teleport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class CooldownManagerTest {

	@Test
	void tracksAndRoundsRemainingTime() {
		AtomicLong now = new AtomicLong(0L);
		CooldownManager cooldowns = new CooldownManager(now::get);
		UUID player = UUID.randomUUID();

		assertThat(cooldowns.remainingSeconds(player)).isZero();

		cooldowns.start(player, 10);
		assertThat(cooldowns.remainingSeconds(player)).isEqualTo(10L);

		now.set(1_500L);
		assertThat(cooldowns.remainingSeconds(player)).isEqualTo(9L);

		now.set(10_000L);
		assertThat(cooldowns.remainingSeconds(player)).isZero();
	}

	@Test
	void zeroSecondsClearsTheCooldown() {
		AtomicLong now = new AtomicLong(0L);
		CooldownManager cooldowns = new CooldownManager(now::get);
		UUID player = UUID.randomUUID();

		cooldowns.start(player, 30);
		cooldowns.start(player, 0);
		assertThat(cooldowns.remainingSeconds(player)).isZero();

		cooldowns.start(player, 30);
		cooldowns.clear(player);
		assertThat(cooldowns.remainingSeconds(player)).isZero();
	}

	@Test
	void pruneDropsExpiredEntries() {
		AtomicLong now = new AtomicLong(0L);
		CooldownManager cooldowns = new CooldownManager(now::get);
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();

		cooldowns.start(first, 5);
		cooldowns.start(second, 50);
		now.set(10_000L);
		cooldowns.prune();

		assertThat(cooldowns.remainingSeconds(first)).isZero();
		assertThat(cooldowns.remainingSeconds(second)).isEqualTo(40L);
	}
}
