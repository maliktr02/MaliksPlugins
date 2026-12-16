package dev.maliks.kits.kit;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.claim.JdbcClaimService;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.kits.api.KitClaimResult;
import dev.maliks.kits.api.KitClaimStatus;
import dev.maliks.kits.api.KitStatus;
import dev.maliks.kits.config.KitDefinition;
import dev.maliks.kits.config.KitItem;
import dev.maliks.kits.config.KitSettings;
import dev.maliks.kits.storage.KitRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KitServiceTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcClaimService claims;
	private KitRepository repository;
	private final List<String> granted = new ArrayList<>();
	private long now = Instant.parse("2026-12-15T12:00:00Z").toEpochMilli();

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("kits.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("core", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__claims.sql")));
		storage.applyMigrations("kits", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		claims = new JdbcClaimService(storage);
		repository = new KitRepository(storage);
		granted.clear();
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private KitServiceImpl service(Set<String> permissions) {
		YamlConfiguration config = new YamlConfiguration();
		config.set("default-cooldown-seconds", 3600);
		config.set("cooldowns.tiers.vip", 0.5);
		config.set("cooldowns.tiers.elite", 0.25);
		config.set("kits.starter.cooldown-seconds", 3600);
		config.set("kits.starter.items", List.of(Map.of("material", "BREAD", "amount", 8)));
		config.set("kits.pvp.cooldown-seconds", 3600);
		config.set("kits.pvp.permission", "maliks.kits.pvp");
		config.set("kits.pvp.items", List.of(Map.of("material", "IRON_SWORD", "amount", 1)));
		config.set("kits.vip.cooldown-seconds", 0);
		config.set("kits.vip.permission", "maliks.kits.vip");
		config.set("kits.vip.one-time", true);
		config.set("kits.vip.items", List.of(Map.of("material", "DIAMOND", "amount", 1)));
		KitSettings settings = KitSettings.load(config);
		Clock clock = new Clock() {
			@Override
			public ZoneId getZone() {
				return ZoneId.of("UTC");
			}

			@Override
			public Clock withZone(ZoneId zone) {
				return this;
			}

			@Override
			public Instant instant() {
				return Instant.ofEpochMilli(now);
			}

			@Override
			public long millis() {
				return now;
			}
		};
		return new KitServiceImpl(settings, claims, repository,
				(playerId, node) -> permissions == null || permissions.contains(node),
				(playerId, kit) -> granted.add(kit.id()), clock);
	}

	@Test
	void unknownKitAndPermissionsAreCheckedBeforeAnyClaim() {
		UUID player = UUID.randomUUID();
		KitServiceImpl service = service(Set.of("maliks.kits.use"));

		assertThat(service.claim(player, "missing").join().status()).isEqualTo(KitClaimStatus.UNKNOWN);
		assertThat(service.claim(player, "pvp").join().status()).isEqualTo(KitClaimStatus.NO_PERMISSION);
		assertThat(service.claim(player, "starter").join().status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(granted).containsExactly("starter");

		KitServiceImpl noUse = service(Set.of());
		assertThat(noUse.claim(player, "starter").join().status()).isEqualTo(KitClaimStatus.NO_PERMISSION);
		assertThat(granted).containsExactly("starter");
	}

	@Test
	void cooldownKitsBlockUntilElapsedAndAreSharedThroughTheRepository() {
		UUID player = UUID.randomUUID();
		KitServiceImpl service = service(Set.of("maliks.kits.use"));

		KitClaimResult first = service.claim(player, "Starter").join();
		assertThat(first.status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(first.kitId()).isEqualTo("starter");
		assertThat(first.cooldownMillis()).isEqualTo(3_600_000L);
		assertThat(granted).containsExactly("starter");

		now += 60_000L;
		KitClaimResult blocked = service.claim(player, "starter").join();
		assertThat(blocked.status()).isEqualTo(KitClaimStatus.ON_COOLDOWN);
		assertThat(blocked.remainingMillis()).isEqualTo(3_540_000L);
		assertThat(granted).containsExactly("starter");

		KitStatus status = service.status(player, "starter").join();
		assertThat(status.ready()).isFalse();
		assertThat(status.remainingMillis()).isEqualTo(3_540_000L);
		assertThat(service.statuses(player).join().get("starter").remainingMillis()).isEqualTo(3_540_000L);

		now += 3_540_000L;
		assertThat(service.claim(player, "starter").join().status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(granted).containsExactly("starter", "starter");
		assertThat(service.status(player, "starter").join().remainingMillis()).isEqualTo(3_600_000L);
	}

	@Test
	void permissionTiersScaleCooldownAndBypassSkipsIt() {
		UUID player = UUID.randomUUID();

		KitServiceImpl vipTier = service(Set.of("maliks.kits.use", "maliks.kits.cooldown.vip"));
		KitClaimResult tierClaim = vipTier.claim(player, "starter").join();
		assertThat(tierClaim.status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(tierClaim.cooldownMillis()).isEqualTo(1_800_000L);

		UUID other = UUID.randomUUID();
		KitServiceImpl both = service(
				Set.of("maliks.kits.use", "maliks.kits.cooldown.vip", "maliks.kits.cooldown.elite"));
		KitClaimResult eliteClaim = both.claim(other, "starter").join();
		assertThat(eliteClaim.cooldownMillis()).isEqualTo(900_000L);

		UUID bypass = UUID.randomUUID();
		KitServiceImpl bypassed = service(Set.of("maliks.kits.use", "maliks.kits.cooldown.bypass"));
		assertThat(bypassed.claim(bypass, "starter").join().cooldownMillis()).isZero();
		assertThat(bypassed.claim(bypass, "starter").join().status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(granted).containsExactly("starter", "starter", "starter", "starter");
	}

	@Test
	void oneTimeKitsUseTheClaimLedgerAndResetClearsThem() {
		UUID player = UUID.randomUUID();
		Set<String> permissions = Set.of("maliks.kits.use", "maliks.kits.vip");
		KitServiceImpl service = service(permissions);

		assertThat(service.status(player, "vip").join().ready()).isTrue();
		KitClaimResult first = service.claim(player, "vip").join();
		assertThat(first.status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(first.cooldownMillis()).isZero();
		assertThat(service.claim(player, "vip").join().status()).isEqualTo(KitClaimStatus.ALREADY_CLAIMED);
		assertThat(granted).containsExactly("vip");

		KitStatus status = service.status(player, "vip").join();
		assertThat(status.oneTime()).isTrue();
		assertThat(status.claimed()).isTrue();
		assertThat(status.ready()).isFalse();
		assertThat(service.statuses(player).join().get("vip").claimed()).isTrue();

		service.reset(player, "vip").join();
		assertThat(service.status(player, "vip").join().ready()).isTrue();
		assertThat(service.claim(player, "vip").join().status()).isEqualTo(KitClaimStatus.CLAIMED);
		assertThat(granted).containsExactly("vip", "vip");

		service.resetAll(player).join();
		assertThat(service.status(player, "vip").join().ready()).isTrue();
		assertThat(service.claim(player, "starter").join().status()).isEqualTo(KitClaimStatus.CLAIMED);
		service.resetAll(player).join();
		assertThat(service.status(player, "starter").join().ready()).isTrue();
	}

	@Test
	void statusesFollowConfigurationOrder() {
		UUID player = UUID.randomUUID();
		KitServiceImpl service = service(Set.of("maliks.kits.use"));
		Map<String, KitStatus> expected = new LinkedHashMap<>();
		expected.put("starter", new KitStatus("starter", false, false, 0L));
		expected.put("pvp", new KitStatus("pvp", false, false, 0L));
		expected.put("vip", new KitStatus("vip", true, false, 0L));

		Map<String, KitStatus> actual = service.statuses(player).join();
		assertThat(actual.keySet()).containsExactly("starter", "pvp", "vip");
		assertThat(actual).containsExactlyEntriesOf(expected);
		assertThat(service.status(player, "missing").join().ready()).isTrue();
		assertThat(KitDefinition.readableMaterial(Material.IRON_SWORD)).isEqualTo("Iron Sword");
		assertThat(new KitItem(Material.BREAD, 1, null, null, null).lore()).isEmpty();
	}
}
