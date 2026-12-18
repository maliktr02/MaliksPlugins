package dev.maliks.jobs.engine;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.jobs.config.JobsSettings;
import dev.maliks.jobs.config.JobsSettings.Job;
import dev.maliks.jobs.storage.JobsRepository.Row;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JobsEngineTest {

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");

	private final List<Row> persisted = new ArrayList<>();
	private final List<Map<String, Object>> paid = new ArrayList<>();
	private final List<String> rewards = new ArrayList<>();
	private final List<String> mirrors = new ArrayList<>();
	private final List<String> levelUps = new ArrayList<>();

	private JobsEngine engine;
	private Job miner;

	@BeforeEach
	void setUp() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("default-curve.base-xp", 100);
		config.set("default-curve.growth-xp", 0);
		config.set("jobs.miner.level-up-money", 100.0);
		config.set("jobs.miner.pay-multiplier-per-level", 0.1);
		config.set("jobs.miner.sources", List.of(Map.of("counter", "block.*", "xp", 2, "money", 1.0)));
		config.set("jobs.miner.bonus-permissions.5", List.of("essentials.heal"));
		JobsSettings settings = JobsSettings.load(config);
		miner = settings.job("miner").orElseThrow();
		engine = new JobsEngine(settings, new JobsEngine.Gateways() {

			@Override
			public void persist(List<Row> rows) {
				persisted.addAll(rows);
			}

			@Override
			public void pay(UUID player, BigDecimal amount) {
				paid.add(Map.of("player", player, "amount", amount));
			}

			@Override
			public void levelReward(UUID player, Job job, int level, BigDecimal amount) {
				rewards.add(job.id() + ":" + level + ":" + amount.toPlainString());
			}

			@Override
			public void mirrorXp(UUID player, String job, long xp) {
				mirrors.add(job + "+" + xp);
			}

			@Override
			public void notifyLevel(UUID player, Job job, int level) {
				levelUps.add(job.id() + "#" + level);
			}
		});
		engine.loadPlayer(ALICE, List.of(), "miner");
	}

	@Test
	void selectedJobEarnsXpMoneyAndMirrors() {
		engine.onIncrement(ALICE, "block.STONE", 5);

		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(0L, 10L);
		assertThat(mirrors).containsExactly("miner+10");
		engine.flush();
		assertThat(paid).singleElement().extracting(entry -> entry.get("amount")).isEqualTo(new BigDecimal("5.00"));
	}

	@Test
	void mirroredAndUnmatchedCountersEarnNothing() {
		engine.onIncrement(ALICE, "jobs-xp.miner", 500);
		engine.onIncrement(ALICE, "kill.ZOMBIE", 3);
		engine.onIncrement(ALICE, "block.STONE", -2);

		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(0L, 0L);
		assertThat(mirrors).isEmpty();
	}

	@Test
	void unselectedAndUnknownPlayersEarnNothing() {
		engine.leave(ALICE);
		engine.onIncrement(ALICE, "block.STONE", 10);
		UUID stranger = UUID.fromString("33333333-3333-3333-3333-333333333333");
		engine.onIncrement(stranger, "block.STONE", 10);

		assertThat(mirrors).isEmpty();
	}

	@Test
	void levelsUpWithRewardAndMultiplier() {
		engine.onIncrement(ALICE, "block.STONE", 50); // 100 XP -> level 1, 55.00 at 1.1x

		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(1L, 0L);
		assertThat(rewards).containsExactly("miner:1:100.0");
		engine.flush();
		assertThat(paid).singleElement().extracting(entry -> entry.get("amount")).isEqualTo(new BigDecimal("55.00"));

		engine.onIncrement(ALICE, "block.STONE", 10); // 20 XP at 1.1x -> 11.00
		engine.flush();
		assertThat(paid).extracting(entry -> (BigDecimal) entry.get("amount")).containsExactly(new BigDecimal("55.00"),
				new BigDecimal("11.00"));
	}

	@Test
	void multiLevelJumpPaysEveryLevel() {
		engine.onIncrement(ALICE, "block.STONE", 250); // 500 XP -> level 5

		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(5L, 0L);
		assertThat(rewards).containsExactly("miner:1:100.0", "miner:2:100.0", "miner:3:100.0", "miner:4:100.0",
				"miner:5:100.0");
	}

	@Test
	void bonusUnlocksAtConfiguredLevel() {
		assertThat(engine.bonusPermissions(ALICE)).isEmpty();

		engine.onIncrement(ALICE, "block.STONE", 250);
		assertThat(engine.bonusPermissions(ALICE)).containsExactly("essentials.heal");
	}

	@Test
	void cheatRecomputesTheLevelFromTheCurve() {
		engine.setCheat(ALICE, "miner", 250);

		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(2L, 50L);
	}

	@Test
	void flushWritesDirtyRowsOnce() {
		engine.onIncrement(ALICE, "block.STONE", 1);

		assertThat(engine.flush()).hasSize(1);
		assertThat(persisted).hasSize(1);
		assertThat(engine.flush()).isEmpty();
	}

	@Test
	void flushOfOnePlayerKeepsOthersInMemory() {
		UUID bob = UUID.fromString("22222222-2222-2222-2222-222222222222");
		engine.loadPlayer(bob, List.of(), "miner");
		engine.onIncrement(ALICE, "block.STONE", 1);
		engine.onIncrement(bob, "block.STONE", 1);

		assertThat(engine.flush(ALICE)).hasSize(1);
		engine.flush();
		assertThat(persisted).hasSize(2);
	}

	@Test
	void storedSelectionSurvivesLoad() {
		engine.loadPlayer(ALICE, List.of(new Row(ALICE, "miner", 40, 1)), "miner");

		assertThat(engine.jobOf(ALICE)).isEqualTo("miner");
		assertThat(engine.progressOf(ALICE, "miner")).containsExactly(1L, 40L);
	}

	@Test
	void unknownStoredSelectionIsDropped() {
		engine.loadPlayer(ALICE, List.of(), "ghost");

		assertThat(engine.jobOf(ALICE)).isNull();
	}
}
