package dev.maliks.auction.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.auction.storage.AuctionRepository.Row;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuctionRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private AuctionRepository repository;

	private static final UUID ALICE = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final UUID BOB = UUID.fromString("22222222-2222-2222-2222-222222222222");
	private static final UUID CAROL = UUID.fromString("33333333-3333-3333-3333-333333333333");

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("auction.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("auction", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new AuctionRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void listingsRoundTripWithNullableFields() {
		long bin = repository.insert(ALICE, "blob-a", AuctionRepository.MODE_BIN, 5_000, null).join();
		long timed = repository.insert(BOB, "blob-b", AuctionRepository.MODE_AUCTION, 100, 9_999L).join();

		Row row = repository.find(timed).join().orElseThrow();
		assertThat(row.seller()).isEqualTo(BOB);
		assertThat(row.item()).isEqualTo("blob-b");
		assertThat(row.priceCents()).isEqualTo(100);
		assertThat(row.bidCents()).isZero();
		assertThat(row.bidder()).isNull();
		assertThat(row.buyer()).isNull();
		assertThat(row.status()).isEqualTo(AuctionRepository.ACTIVE);
		assertThat(row.expiresAt()).isEqualTo(9_999L);
		assertThat(repository.find(bin).join().orElseThrow().expiresAt()).isNull();

		assertThat(repository.activePage(10, 0).join()).extracting(Row::id).containsExactly(timed, bin);
		assertThat(repository.countActive().join()).isEqualTo(2);
		assertThat(repository.countActiveBy(ALICE).join()).isEqualTo(1);
	}

	@Test
	void buyNowIsClaimedByTheFirstFlipAlone() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_BIN, 5_000, null).join();

		assertThat(repository.claimBin(id, BOB).join()).isEqualTo(1);
		assertThat(repository.claimBin(id, CAROL).join()).isZero();

		Row row = repository.find(id).join().orElseThrow();
		assertThat(row.status()).isEqualTo(AuctionRepository.SOLD);
		assertThat(row.buyer()).isEqualTo(BOB);
	}

	@Test
	void bidsOnlyRaiseFromTheExpectedAmount() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_AUCTION, 100, 9_999L).join();

		assertThat(repository.placeBid(id, 0, 150, BOB).join()).isEqualTo(1);
		assertThat(repository.placeBid(id, 0, 200, CAROL).join()).isZero();
		assertThat(repository.placeBid(id, 150, 200, CAROL).join()).isEqualTo(1);

		Row row = repository.find(id).join().orElseThrow();
		assertThat(row.bidCents()).isEqualTo(200);
		assertThat(row.bidder()).isEqualTo(CAROL);
	}

	@Test
	void auctionsEndByBidPresence() {
		long withBid = repository.insert(ALICE, "a", AuctionRepository.MODE_AUCTION, 100, 1L).join();
		repository.placeBid(withBid, 0, 150, BOB).join();
		long noBid = repository.insert(ALICE, "b", AuctionRepository.MODE_AUCTION, 100, 1L).join();
		long stillActive = repository.insert(ALICE, "c", AuctionRepository.MODE_AUCTION, 100, Long.MAX_VALUE).join();

		assertThat(repository.dueAuctions(5L).join()).extracting(Row::id).containsExactlyInAnyOrder(withBid, noBid);
		assertThat(repository.endSold(withBid, 5L).join()).isEqualTo(1);
		assertThat(repository.endSold(noBid, 5L).join()).isZero();
		assertThat(repository.endUnsold(noBid, 5L).join()).isEqualTo(1);
		assertThat(repository.endUnsold(stillActive, 5L).join()).isZero();

		Row sold = repository.find(withBid).join().orElseThrow();
		assertThat(sold.status()).isEqualTo(AuctionRepository.SOLD);
		assertThat(sold.buyer()).isEqualTo(BOB);
	}

	@Test
	void adminRemoveHitsActiveListingsOnly() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_BIN, 5_000, null).join();

		assertThat(repository.adminRemove(id).join()).isEqualTo(1);
		assertThat(repository.adminRemove(id).join()).isZero();
		assertThat(repository.pendingFor(ALICE).join()).extracting(Row::id).containsExactly(id);
	}

	@Test
	void cancelAndPendingAndClose() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_BIN, 5_000, null).join();

		assertThat(repository.cancel(id, BOB).join()).isZero();
		assertThat(repository.cancel(id, ALICE).join()).isEqualTo(1);
		assertThat(repository.pendingFor(ALICE).join()).extracting(Row::id).containsExactly(id);
		assertThat(repository.pendingFor(BOB).join()).isEmpty();

		assertThat(repository.markClosed(id).join()).isEqualTo(1);
		assertThat(repository.pendingFor(ALICE).join()).isEmpty();
	}

	@Test
	void soldItemsWaitForTheBuyerThenClose() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_BIN, 5_000, null).join();
		repository.claimBin(id, BOB).join();

		assertThat(repository.pendingFor(BOB).join()).extracting(Row::id).containsExactly(id);
		assertThat(repository.pendingFor(ALICE).join()).isEmpty();

		repository.addBid(id, BOB, 5_000).join();
		repository.markRefunded(id, BOB).join();
		repository.markClosed(id).join();

		assertThat(repository.pendingFor(BOB).join()).isEmpty();
	}

	@Test
	void closedListingsCannotBeClosedAgainAndActiveOnesAreGuarded() {
		long id = repository.insert(ALICE, "blob", AuctionRepository.MODE_BIN, 5_000, null).join();

		assertThat(repository.markClosed(id).join()).isZero();
		repository.cancel(id, ALICE).join();
		assertThat(repository.markClosed(id).join()).isEqualTo(1);
		assertThat(repository.markClosed(id).join()).isZero();
	}
}
