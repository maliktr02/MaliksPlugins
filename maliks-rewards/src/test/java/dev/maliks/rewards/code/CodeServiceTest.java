package dev.maliks.rewards.code;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.claim.JdbcClaimService;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.rewards.api.CodeStatus;
import dev.maliks.rewards.config.CodeDefinition;
import dev.maliks.rewards.config.Grant;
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

class CodeServiceTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcClaimService claims;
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
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private CodeService service(Map<String, CodeDefinition> codes, Instant now) {
		return new CodeService(codes, claims, storage, Clock.fixed(now, ZoneId.of("UTC")), null,
				(player, source, grant, values) -> granted.add(source));
	}

	private static CodeDefinition definition(String code, int maxUses, Instant expiresAt) {
		return new CodeDefinition(code, maxUses, expiresAt, "", new Grant(new BigDecimal("50"), List.of(), List.of()));
	}

	@Test
	void codeCanOnlyBeRedeemedOncePerPlayer() {
		Map<String, CodeDefinition> codes = new LinkedHashMap<>();
		codes.put("WELCOME", definition("WELCOME", 0, null));
		CodeService service = service(codes, Instant.parse("2026-12-15T12:00:00Z"));
		UUID player = UUID.randomUUID();

		assertThat(service.redeem(player, " welcome ").join().status()).isEqualTo(CodeStatus.REDEEMED);
		assertThat(service.redeem(player, "WELCOME").join().status()).isEqualTo(CodeStatus.ALREADY_REDEEMED);
		assertThat(granted).containsExactly("code:WELCOME");
		assertThat(service.uses("WELCOME").join()).isEqualTo(1);
	}

	@Test
	void globalUseLimitIsEnforcedAndFailedReservationsReleaseTheClaim() {
		Map<String, CodeDefinition> codes = new LinkedHashMap<>();
		codes.put("LIMITED", definition("LIMITED", 2, null));
		CodeService service = service(codes, Instant.parse("2026-12-15T12:00:00Z"));

		assertThat(service.redeem(UUID.randomUUID(), "LIMITED").join().status()).isEqualTo(CodeStatus.REDEEMED);
		assertThat(service.redeem(UUID.randomUUID(), "LIMITED").join().status()).isEqualTo(CodeStatus.REDEEMED);
		UUID rejected = UUID.randomUUID();
		assertThat(service.redeem(rejected, "LIMITED").join().status()).isEqualTo(CodeStatus.EXHAUSTED);
		assertThat(claims.isClaimed(rejected, "code:LIMITED", "once").join()).isFalse();
		assertThat(granted).hasSize(2);
		assertThat(service.uses("LIMITED").join()).isEqualTo(2);
	}

	@Test
	void unknownAndExpiredCodesAreRejected() {
		Map<String, CodeDefinition> codes = new LinkedHashMap<>();
		codes.put("OLD", definition("OLD", 0, Instant.parse("2026-01-01T00:00:00Z")));
		CodeService service = service(codes, Instant.parse("2026-12-15T12:00:00Z"));

		assertThat(service.redeem(UUID.randomUUID(), "NOPE").join().status()).isEqualTo(CodeStatus.UNKNOWN);
		assertThat(service.redeem(UUID.randomUUID(), "OLD").join().status()).isEqualTo(CodeStatus.EXPIRED);
		assertThat(granted).isEmpty();
	}
}
