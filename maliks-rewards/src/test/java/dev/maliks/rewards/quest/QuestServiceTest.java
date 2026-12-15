package dev.maliks.rewards.quest;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.claim.JdbcClaimService;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.rewards.api.QuestClaimStatus;
import dev.maliks.rewards.api.QuestStatus;
import dev.maliks.rewards.config.Grant;
import dev.maliks.rewards.config.QuestDefinition;
import dev.maliks.rewards.objective.JdbcObjectiveTracker;
import dev.maliks.rewards.period.DayPeriod;
import dev.maliks.rewards.period.PeriodType;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestServiceTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcClaimService claims;
	private JdbcObjectiveTracker tracker;
	private final List<String> granted = new ArrayList<>();

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("rewards.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("core", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__claims.sql")));
		storage.applyMigrations("rewards", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		claims = new JdbcClaimService(storage);
		tracker = new JdbcObjectiveTracker(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private QuestService service(boolean autoClaim) {
		Map<String, QuestDefinition> quests = new LinkedHashMap<>();
		quests.put("miner", new QuestDefinition("miner", "break.stone", 5, PeriodType.DAILY, "",
				new Grant(new BigDecimal("10"), List.of(), List.of())));
		quests.put("hunter", new QuestDefinition("hunter", "kill.zombie", 2, PeriodType.DAILY, "",
				new Grant(new BigDecimal("20"), List.of(), List.of())));
		Clock clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneId.of("UTC"));
		return new QuestService(quests, autoClaim, tracker, claims, new DayPeriod(ZoneId.of("UTC"), 0), clock, null,
				(player, source, grant, values) -> granted.add(source));
	}

	@Test
	void progressAccumulatesAndClaimRequiresTarget() {
		QuestService service = service(false);
		UUID player = UUID.randomUUID();

		service.addProgress(player, "break.stone", 3).join();
		assertThat(service.claim(player, "miner").join().status()).isEqualTo(QuestClaimStatus.INCOMPLETE);

		service.addProgress(player, "break.stone", 2).join();
		QuestStatus status = service.statuses(player).join().stream().filter(quest -> quest.id().equals("miner"))
				.findFirst().orElseThrow();
		assertThat(status.completed()).isTrue();
		assertThat(status.canClaim()).isTrue();

		assertThat(service.claim(player, "miner").join().status()).isEqualTo(QuestClaimStatus.CLAIMED);
		assertThat(service.claim(player, "miner").join().status()).isEqualTo(QuestClaimStatus.ALREADY_CLAIMED);
		assertThat(granted).containsExactly("quest:miner");
	}

	@Test
	void autoClaimPaysOnceWhenTargetIsReached() {
		QuestService service = service(true);
		UUID player = UUID.randomUUID();

		service.addProgress(player, "kill.zombie", 2).join();
		service.addProgress(player, "kill.zombie", 1).join();

		assertThat(granted).containsExactly("quest:hunter");
		assertThat(tracker.progress(player, "kill.zombie", "2026-12-15").join()).isEqualTo(3);
	}

	@Test
	void objectivesOfOtherTypesAreIndependent() {
		QuestService service = service(false);
		UUID player = UUID.randomUUID();

		service.addProgress(player, "break.stone", 10).join();

		QuestStatus hunter = service.statuses(player).join().stream().filter(quest -> quest.id().equals("hunter"))
				.findFirst().orElseThrow();
		assertThat(hunter.progress()).isZero();
		assertThat(hunter.canClaim()).isFalse();
		assertThat(service.claim(player, "missing").join().status()).isEqualTo(QuestClaimStatus.UNKNOWN);
	}
}
