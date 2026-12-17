package dev.maliks.afk.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AfkEngineTest {

	private static final long TIMEOUT = 60_000;

	private final List<UUID> enters = new ArrayList<>();
	private final List<UUID> exits = new ArrayList<>();
	private AfkEngine engine;

	private static final UUID PLAYER = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BYPASSED = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		engine = new AfkEngine(Predicate.isEqual(BYPASSED), new AfkEngine.Sink() {

			@Override
			public void onEnter(UUID player) {
				enters.add(player);
			}

			@Override
			public void onExit(UUID player) {
				exits.add(player);
			}
		});
		engine.track(PLAYER, 0);
		engine.track(BYPASSED, 0);
	}

	@Test
	void idlePlayerGoesAfkOnce() {
		assertThat(engine.tick(TIMEOUT - 1, TIMEOUT)).isZero();
		assertThat(engine.tick(TIMEOUT, TIMEOUT)).isEqualTo(1);
		assertThat(engine.tick(TIMEOUT * 2, TIMEOUT)).isZero();

		assertThat(engine.isAfk(PLAYER)).isTrue();
		assertThat(enters).containsExactly(PLAYER);
	}

	@Test
	void bypassedPlayersStayActive() {
		engine.tick(TIMEOUT * 5, TIMEOUT);

		assertThat(engine.isAfk(BYPASSED)).isFalse();
		assertThat(enters).doesNotContain(BYPASSED);
	}

	@Test
	void activityBringsPlayersBackOnce() {
		engine.tick(TIMEOUT, TIMEOUT);

		assertThat(engine.activity(PLAYER, TIMEOUT + 1)).isTrue();
		assertThat(engine.activity(PLAYER, TIMEOUT + 2)).isFalse();

		assertThat(engine.isAfk(PLAYER)).isFalse();
		assertThat(exits).containsExactly(PLAYER);
	}

	@Test
	void manualToggleWorksBothWays() {
		assertThat(engine.toggle(PLAYER, 0)).isTrue();
		assertThat(engine.toggle(PLAYER, 1000)).isFalse();

		assertThat(enters).containsExactly(PLAYER);
		assertThat(exits).containsExactly(PLAYER);
	}

	@Test
	void manualAfkIgnoresTheBypassCheck() {
		assertThat(engine.toggle(BYPASSED, 0)).isTrue();
		assertThat(engine.isAfk(BYPASSED)).isTrue();
	}

	@Test
	void quittingAnAfkPlayerReportsAnExit() {
		engine.tick(TIMEOUT, TIMEOUT);

		engine.forget(PLAYER, TIMEOUT);

		assertThat(engine.awayPlayers()).isEmpty();
		assertThat(exits).containsExactly(PLAYER);
	}

	@Test
	void trackedPlayersAreInitiallyActive() {
		engine.activity(BYPASSED, 5);
		engine.tick(5 + TIMEOUT, TIMEOUT);

		assertThat(engine.awayPlayers()).containsExactly(PLAYER);
	}
}
