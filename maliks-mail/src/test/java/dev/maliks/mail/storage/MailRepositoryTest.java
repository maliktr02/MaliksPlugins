package dev.maliks.mail.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.mail.storage.MailRepository.Row;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MailRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private MailRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("mail.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("mail", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new MailRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void insertedMailRoundTripsAndGetsIncreasingIds() {
		long first = repository.insert(ALICE, BOB, "hello", 0).join();
		long second = repository.insert(ALICE, BOB, "", 1250).join();

		assertThat(second).isGreaterThan(first);

		Row row = repository.find(BOB, second).join().orElseThrow();
		assertThat(row.sender()).isEqualTo(ALICE);
		assertThat(row.body()).isEmpty();
		assertThat(row.moneyCents()).isEqualTo(1250);
		assertThat(row.readAt()).isNull();
		assertThat(row.claimed()).isFalse();
	}

	@Test
	void inboxPagesNewestFirstAndCountsSeparateReadState() {
		long first = repository.insert(ALICE, BOB, "one", 0).join();
		long second = repository.insert(ALICE, BOB, "two", 0).join();
		long third = repository.insert(ALICE, BOB, "three", 0).join();
		repository.insert(ALICE, ALICE, "mine", 0).join();

		assertThat(repository.inbox(BOB, 2, 0).join()).extracting(Row::id).containsExactly(third, second);
		assertThat(repository.inbox(BOB, 2, 2).join()).extracting(Row::id).containsExactly(first);
		assertThat(repository.count(BOB).join()).isEqualTo(3);

		assertThat(repository.unreadCount(BOB).join()).isEqualTo(3);
		repository.markRead(third).join();
		assertThat(repository.unreadCount(BOB).join()).isEqualTo(2);
	}

	@Test
	void markReadOnlyFlipsUnreadMailOnce() {
		long id = repository.insert(ALICE, BOB, "hello", 0).join();

		assertThat(repository.markRead(id).join()).isEqualTo(1);
		assertThat(repository.markRead(id).join()).isZero();
	}

	@Test
	void moneyClaimsWinExactlyOnceUntilUnclaimed() {
		long id = repository.insert(ALICE, BOB, "", 500).join();
		long plain = repository.insert(ALICE, BOB, "no cash", 0).join();

		assertThat(repository.claimMoney(plain).join()).isFalse();
		assertThat(repository.claimMoney(id).join()).isTrue();
		assertThat(repository.claimMoney(id).join()).isFalse();

		assertThat(repository.unclaimMoney(id).join()).isEqualTo(1);
		assertThat(repository.claimMoney(id).join()).isTrue();
	}

	@Test
	void deleteAndClearAreScopedToTheRecipient() {
		long aliceId = repository.insert(ALICE, ALICE, "to alice", 0).join();
		repository.insert(ALICE, BOB, "to bob", 0).join();

		assertThat(repository.delete(ALICE, aliceId).join()).isEqualTo(1);
		assertThat(repository.delete(ALICE, aliceId).join()).isZero();
		assertThat(repository.count(ALICE).join()).isZero();
		assertThat(repository.count(BOB).join()).isEqualTo(1);

		repository.insert(ALICE, ALICE, "again", 0).join();
		repository.insert(BOB, ALICE, "once more", 0).join();
		assertThat(repository.clear(ALICE).join()).isEqualTo(2);
		assertThat(repository.count(ALICE).join()).isZero();
		assertThat(repository.count(BOB).join()).isEqualTo(1);
	}
}
