package dev.maliks.core.common.claim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.claim.ClaimResult;
import dev.maliks.api.claim.ClaimStatus;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcClaimServiceTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcClaimService claims;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("core.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("core", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__claims.sql")));
		claims = new JdbcClaimService(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void firstClaimWinsAndSecondIsAlreadyClaimed() {
		UUID player = UUID.randomUUID();

		ClaimResult first = claims.claim(player, "daily", "2026-12-15").join();
		ClaimResult second = claims.claim(player, "daily", "2026-12-15").join();

		assertThat(first.status()).isEqualTo(ClaimStatus.CLAIMED);
		assertThat(first.claimed()).isTrue();
		assertThat(second.status()).isEqualTo(ClaimStatus.ALREADY_CLAIMED);
		assertThat(second.claimed()).isFalse();
		assertThat(second.claimedAt()).isEqualTo(first.claimedAt());
	}

	@Test
	void differentPeriodsAndPlayersAreIndependent() {
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();

		assertThat(claims.claim(first, "daily", "2026-12-15").join().claimed()).isTrue();
		assertThat(claims.claim(first, "daily", "2026-12-16").join().claimed()).isTrue();
		assertThat(claims.claim(second, "daily", "2026-12-15").join().claimed()).isTrue();
		assertThat(claims.claim(first, "quest:miner", "2026-12-15").join().claimed()).isTrue();
	}

	@Test
	void concurrentClaimsOnlyGrantOnce() {
		UUID player = UUID.randomUUID();
		List<CompletableFuture<ClaimResult>> futures = new ArrayList<>();
		for (int index = 0; index < 20; index++) {
			futures.add(claims.claim(player, "daily", "2026-12-15"));
		}
		long claimed = futures.stream().map(CompletableFuture::join).filter(ClaimResult::claimed).count();

		assertThat(claimed).isEqualTo(1);
	}

	@Test
	void isClaimedAndHistoryReflectStoredRows() {
		UUID player = UUID.randomUUID();
		claims.claim(player, "daily", "2026-12-15").join();
		claims.claim(player, "daily", "2026-12-16").join();

		assertThat(claims.isClaimed(player, "daily", "2026-12-15").join()).isTrue();
		assertThat(claims.isClaimed(player, "daily", "2026-12-17").join()).isFalse();
		assertThat(claims.history(player, 10).join()).hasSize(2).extracting(record -> record.periodKey())
				.containsExactlyInAnyOrder("2026-12-15", "2026-12-16");
	}

	@Test
	void revokeAllowsClaimingAgain() {
		UUID player = UUID.randomUUID();
		claims.claim(player, "daily", "2026-12-15").join();

		assertThat(claims.revoke(player, "daily", "2026-12-15").join()).isTrue();
		assertThat(claims.revoke(player, "daily", "2026-12-15").join()).isFalse();
		assertThat(claims.claim(player, "daily", "2026-12-15").join().claimed()).isTrue();
	}

	@Test
	void revokeAllRemovesEveryPeriod() {
		UUID player = UUID.randomUUID();
		claims.claim(player, "daily", "2026-12-15").join();
		claims.claim(player, "daily", "2026-12-16").join();
		claims.claim(player, "quest:miner", "2026-12-15").join();

		assertThat(claims.revokeAll(player, "daily").join()).isEqualTo(2);
		assertThat(claims.isClaimed(player, "quest:miner", "2026-12-15").join()).isTrue();
	}

	@Test
	void rejectsBlankKeys() {
		UUID player = UUID.randomUUID();
		assertThatThrownBy(() -> claims.claim(player, " ", "2026-12-15")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> claims.claim(player, "daily", "")).isInstanceOf(IllegalArgumentException.class);
	}
}
