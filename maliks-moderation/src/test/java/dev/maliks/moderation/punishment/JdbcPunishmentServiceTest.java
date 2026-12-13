package dev.maliks.moderation.punishment;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.moderation.PunishmentAppliedEvent;
import dev.maliks.api.moderation.PunishmentRevokedEvent;
import dev.maliks.core.common.event.SimpleEventBus;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.moderation.api.Punishment;
import dev.maliks.moderation.api.PunishmentRequest;
import dev.maliks.moderation.api.PunishmentType;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcPunishmentServiceTest {

	private static final UUID ACTOR = UUID.randomUUID();

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcPunishmentService service;
	private final List<PunishmentAppliedEvent> applied = new CopyOnWriteArrayList<>();
	private final List<PunishmentRevokedEvent> revoked = new CopyOnWriteArrayList<>();

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("moderation.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("moderation", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));

		SimpleEventBus bus = new SimpleEventBus(Runnable::run, Logger.getLogger("ModerationTest"));
		bus.subscribe(PunishmentAppliedEvent.class, applied::add);
		bus.subscribe(PunishmentRevokedEvent.class, revoked::add);
		service = new JdbcPunishmentService(storage, bus, "test", Logger.getLogger("ModerationTest"));
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void storesAPermanentBanAndPublishesAnEvent() {
		UUID target = UUID.randomUUID();

		Punishment ban = service.apply(request(PunishmentType.BAN, target, null)).join();

		assertThat(ban.id()).isPositive();
		assertThat(ban.permanent()).isTrue();
		assertThat(ban.active(System.currentTimeMillis())).isTrue();
		assertThat(ban.server()).isEqualTo("test");
		assertThat(service.find(ban.id()).join()).contains(ban);
		assertThat(service.activeBan(target).join()).contains(ban);
		assertThat(applied).hasSize(1);
		assertThat(applied.get(0).id()).isEqualTo(ban.id());
		assertThat(applied.get(0).type()).isEqualTo("BAN");
	}

	@Test
	void storesATemporaryBanWithAnExpiry() {
		UUID target = UUID.randomUUID();
		long before = System.currentTimeMillis();

		Punishment ban = service.apply(request(PunishmentType.BAN, target, Duration.ofHours(2))).join();

		assertThat(ban.permanent()).isFalse();
		assertThat(ban.expiresAt()).isBetween(before + 7_200_000L, System.currentTimeMillis() + 7_200_000L);
		assertThat(service.activeBan(target).join()).contains(ban);
	}

	@Test
	void ignoresExpiredAndRevokedPunishments() {
		UUID target = UUID.randomUUID();
		long now = System.currentTimeMillis();
		storage.insert(
				"INSERT INTO mod_punishments (type, target_uuid, target_name, actor_uuid, actor_name, reason,"
						+ " server, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
				PunishmentType.BAN, target, "Target", ACTOR, "Admin", "old ban", "test", now - 10_000L, now - 5_000L)
				.join();

		assertThat(service.activeBan(target).join()).isEmpty();

		Punishment permanent = service.apply(request(PunishmentType.BAN, target, null)).join();
		assertThat(service.activeBan(target).join()).isPresent();

		assertThat(service.revoke(permanent.id(), ACTOR, "Admin", "appeal").join()).isTrue();
		assertThat(service.activeBan(target).join()).isEmpty();
	}

	@Test
	void revokesOnlyOnce() {
		Punishment ban = service.apply(request(PunishmentType.BAN, UUID.randomUUID(), null)).join();

		assertThat(service.revoke(ban.id(), ACTOR, "Admin", "appeal").join()).isTrue();
		assertThat(service.revoke(ban.id(), ACTOR, "Admin", "appeal").join()).isFalse();

		Punishment stored = service.find(ban.id()).join().orElseThrow();
		assertThat(stored.revoked()).isTrue();
		assertThat(stored.revokedBy()).isEqualTo(ACTOR);
		assertThat(stored.revokeReason()).isEqualTo("appeal");
		assertThat(revoked).hasSize(1);
		assertThat(revoked.get(0).reason()).isEqualTo("appeal");
	}

	@Test
	void returnsHistoryNewestFirst() {
		UUID target = UUID.randomUUID();
		Punishment first = service.apply(request(PunishmentType.WARN, target, null)).join();
		Punishment second = service.apply(request(PunishmentType.MUTE, target, Duration.ofMinutes(10))).join();
		Punishment third = service.apply(request(PunishmentType.BAN, target, null)).join();

		List<Punishment> history = service.history(target, 10).join();

		assertThat(history).extracting(Punishment::id).containsExactly(third.id(), second.id(), first.id());
		assertThat(service.history(target, 2).join()).hasSize(2);
	}

	@Test
	void warningsAreFilteredFromHistory() {
		UUID target = UUID.randomUUID();
		service.apply(request(PunishmentType.WARN, target, null)).join();
		service.apply(request(PunishmentType.WARN, target, null)).join();
		service.apply(request(PunishmentType.BAN, target, null)).join();

		List<Punishment> warnings = service.warnings(target, 10).join();

		assertThat(warnings).hasSize(2);
		assertThat(warnings).allMatch(warning -> warning.type() == PunishmentType.WARN);
	}

	@Test
	void muteCacheFollowsAppliedAndRevokedMutes() {
		UUID target = UUID.randomUUID();
		assertThat(service.muted(target)).isFalse();

		Punishment mute = service.apply(request(PunishmentType.MUTE, target, Duration.ofMinutes(30))).join();

		assertThat(service.muted(target)).isTrue();
		assertThat(service.muteExpiresAt(target)).contains(mute.expiresAt());

		assertThat(service.revoke(mute.id(), ACTOR, "Admin", "sorry").join()).isTrue();
		assertThat(service.muted(target)).isFalse();
		assertThat(service.muteExpiresAt(target)).isEmpty();
	}

	@Test
	void permanentMutesNeverExpireInTheCache() {
		UUID target = UUID.randomUUID();
		service.apply(request(PunishmentType.MUTE, target, null)).join();

		assertThat(service.muteExpiresAt(target)).contains(Long.MAX_VALUE);
	}

	@Test
	void refreshMuteLoadsTheActiveMuteFromTheDatabase() {
		UUID target = UUID.randomUUID();
		long now = System.currentTimeMillis();
		storage.insert(
				"INSERT INTO mod_punishments (type, target_uuid, target_name, actor_uuid, actor_name, reason,"
						+ " server, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
				PunishmentType.MUTE, target, "Target", ACTOR, "Admin", "login mute", "test", now, now + 60_000L).join();

		assertThat(service.muted(target)).isFalse();
		service.refreshMute(target).join();

		assertThat(service.muted(target)).isTrue();
		assertThat(service.muteExpiresAt(target)).hasValue(now + 60_000L);
	}

	@Test
	void refreshMuteDropsExpiredMutes() {
		UUID target = UUID.randomUUID();
		long now = System.currentTimeMillis();
		storage.insert(
				"INSERT INTO mod_punishments (type, target_uuid, target_name, actor_uuid, actor_name, reason,"
						+ " server, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
				PunishmentType.MUTE, target, "Target", ACTOR, "Admin", "expired mute", "test", now - 120_000L,
				now - 60_000L).join();

		service.refreshMute(target).join();

		assertThat(service.muted(target)).isFalse();
	}

	private static PunishmentRequest request(PunishmentType type, UUID target, Duration duration) {
		return new PunishmentRequest(type, target, "Target", ACTOR, "Admin", "testing", duration);
	}
}
