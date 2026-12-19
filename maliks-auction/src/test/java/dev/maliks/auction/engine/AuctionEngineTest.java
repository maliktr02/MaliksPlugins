package dev.maliks.auction.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.auction.config.AuctionSettings;
import dev.maliks.auction.engine.AuctionEngine.Gateways;
import dev.maliks.auction.engine.AuctionEngine.Outcome;
import dev.maliks.auction.storage.AuctionRepository;
import dev.maliks.auction.storage.AuctionRepository.Row;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AuctionEngineTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private AuctionRepository repository;
	private FakeGateways gateways;
	private AuctionEngine engine;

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
		gateways = new FakeGateways();
		engine = new AuctionEngine(AuctionSettings.load(new YamlConfiguration()), repository, gateways);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private static final class FakeGateways implements Gateways {

		final Map<UUID, BigDecimal> balances = new HashMap<>();
		long now = 1_000_000L;

		FakeGateways() {
			for (UUID player : List.of(ALICE, BOB, CAROL)) {
				balances.put(player, BigDecimal.valueOf(1_000));
			}
		}

		@Override
		public long now() {
			return now;
		}

		@Override
		public boolean withdraw(UUID player, BigDecimal amount) {
			BigDecimal balance = balances.get(player);
			if (balance.compareTo(amount) < 0) {
				return false;
			}
			balances.put(player, balance.subtract(amount));
			return true;
		}

		@Override
		public boolean deposit(UUID player, BigDecimal amount) {
			balances.merge(player, amount, BigDecimal::add);
			return true;
		}

		@Override
		public String displayName(Row row) {
			return row.item();
		}
	}

	private long listBin(UUID seller, long priceCents) {
		return list(seller, "blob", true, priceCents, 0);
	}

	private long listAuction(UUID seller, String blob, long priceCents, long minutes) {
		return list(seller, blob, false, priceCents, minutes);
	}

	private long list(UUID seller, String blob, boolean bin, long priceCents, long minutes) {
		return (Long) engine.list(seller, blob, "diamond", bin, priceCents, minutes).join().placeholders().get("id");
	}

	@Test
	void listingCountsAgainstThePerPlayerLimit() {
		for (int i = 0; i < 10; i++) {
			listBin(ALICE, 100);
		}
		Outcome overflow = engine.list(ALICE, "blob", "diamond", true, 100, 0).join();

		assertThat(overflow.key()).isEqualTo("ah.listing-limit");
		assertThat(engine.list(BOB, "blob", "diamond", true, 100, 0).join().key()).isEqualTo("ah.listed");
	}

	@Test
	void timedListingsGetAnExpiryFromTheClock() {
		long id = listAuction(ALICE, "blob", 100, 60);

		Row row = repository.find(id).join().orElseThrow();
		assertThat(row.expiresAt()).isEqualTo(1_000_000L + 60 * 60_000L);
	}

	@Test
	void buyNowMovesMoneyOnceAndTheLoserIsRefunded() {
		long id = listBin(ALICE, 500);

		List<Outcome> outcomes = engine.buy(BOB, id, "Bob").join();
		assertThat(outcomes).extracting(Outcome::key).containsExactly("ah.bought", "ah.sold-to");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("995.00");
		assertThat(gateways.balances.get(ALICE)).isEqualByComparingTo("1004.75"); // 5.00 minus 5% tax
		assertThat(repository.find(id).join().orElseThrow().buyer()).isEqualTo(BOB);

		// A second purchase loses the flip and gets its money straight back.
		List<Outcome> loser = engine.buy(CAROL, id, "Carol").join();
		assertThat(loser).singleElement().extracting(Outcome::key).isEqualTo("ah.not-found");
		assertThat(gateways.balances.get(CAROL)).isEqualByComparingTo("1000.00");
	}

	@Test
	void sellersCannotBuyTheirOwnListing() {
		long id = listBin(ALICE, 500);

		assertThat(engine.buy(ALICE, id, "Alice").join()).singleElement().extracting(Outcome::key)
				.isEqualTo("ah.self-action");
	}

	@Test
	void outbidBiddersAreRefundedOnTheSpot() {
		long id = listAuction(ALICE, "blob", 100, 60);

		assertThat(engine.bid(BOB, id).join()).singleElement().extracting(Outcome::key).isEqualTo("ah.bid-placed");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("999.00"); // 1.00 escrowed

		assertThat(engine.bid(CAROL, id).join()).extracting(Outcome::key).contains("ah.bid-placed");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("1000.00"); // refunded
		assertThat(gateways.balances.get(CAROL)).isEqualByComparingTo("998.90"); // 1.10 escrowed (10% step)
	}

	@Test
	void raisingYourOwnBidOnlyChargesTheDifference() {
		long id = listAuction(ALICE, "blob", 100, 60);
		engine.bid(BOB, id).join();

		engine.bid(BOB, id).join();

		// 1.00 then 1.10: total escrow 1.10, not 2.10.
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("998.90");
	}

	@Test
	void cancellingAnAuctionReleasesTheEscrow() {
		long id = listAuction(ALICE, "blob", 100, 60);
		engine.bid(BOB, id).join();

		assertThat(engine.cancel(ALICE, id).join()).extracting(Outcome::key).contains("ah.cancelled");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("1000.00");
	}

	@Test
	void adminRemoveRefundsBidderAndQueuesSeller() {
		long id = listAuction(ALICE, "blob", 100, 60);
		engine.bid(BOB, id).join(); // 1.00 escrowed

		List<Outcome> outcomes = engine.adminRemove(CAROL, id).join();

		assertThat(outcomes).extracting(Outcome::key).containsExactly("ah.refunded", "ah.removed-notice", "ah.removed");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("1000.00");
		assertThat(repository.find(id).join().orElseThrow().status()).isEqualTo(AuctionRepository.CANCELLED);

		// A second removal loses the flip.
		assertThat(engine.adminRemove(CAROL, id).join()).singleElement().extracting(Outcome::key)
				.isEqualTo("ah.not-found");
	}

	@Test
	void consoleRemovalReportsOnlyTheSeller() {
		long id = listBin(ALICE, 500);

		assertThat(engine.adminRemove(null, id).join()).singleElement().extracting(Outcome::key)
				.isEqualTo("ah.removed-notice");
	}

	@Test
	void sweepPaysTheSellerNetOfTaxAndEndsUnsoldListings() {
		long soldId = listAuction(ALICE, "blob", 1000, 60);
		engine.bid(BOB, soldId).join(); // escrowed 10.00
		long dudId = listAuction(ALICE, "other", 500, 10);
		gateways.now = Long.MAX_VALUE / 2; // clock past both deadlines

		List<Outcome> outcomes = engine.sweep().join();

		assertThat(outcomes).extracting(Outcome::key).containsExactlyInAnyOrder("ah.expired-sold", "ah.expired-nobid");
		// Bob's escrowed 10.00 minus 5% tax reaches Alice; the escrow was never hers
		// before.
		assertThat(gateways.balances.get(ALICE)).isEqualByComparingTo("1009.50");
		Row sold = repository.find(soldId).join().orElseThrow();
		assertThat(sold.status()).isEqualTo(AuctionRepository.SOLD);
		assertThat(sold.buyer()).isEqualTo(BOB);
		assertThat(repository.find(dudId).join().orElseThrow().status()).isEqualTo(AuctionRepository.EXPIRED);
	}

	@Test
	void bidsOnBuyNowOrGoneListingsAreRejected() {
		long binId = listBin(ALICE, 500);
		assertThat(engine.bid(BOB, binId).join()).singleElement().extracting(Outcome::key).isEqualTo("ah.not-found");
		assertThat(engine.bid(BOB, 4242).join()).singleElement().extracting(Outcome::key).isEqualTo("ah.not-found");
	}

	@Test
	void poorBiddersGetNothingAndKeepTheirMoney() {
		long id = listAuction(ALICE, "blob", 100_001, 60);

		assertThat(engine.bid(BOB, id).join()).singleElement().extracting(Outcome::key)
				.isEqualTo("ah.not-enough-money");
		assertThat(gateways.balances.get(BOB)).isEqualByComparingTo("1000.00");
		assertThat(repository.find(id).join().orElseThrow().bidder()).isNull();
	}

	@Test
	void nextBidRoundsUpToWholeCents() {
		Row row = new Row(1, ALICE, "blob", AuctionRepository.MODE_AUCTION, 100, 105, BOB, null,
				AuctionRepository.ACTIVE, 0, null);
		assertThat(engine.nextBid(row)).isEqualTo(116); // 105 * 1.1 = 115.5 → 116

		Row fresh = new Row(2, ALICE, "blob", AuctionRepository.MODE_AUCTION, 250, 0, null, null,
				AuctionRepository.ACTIVE, 0, null);
		assertThat(engine.nextBid(fresh)).isEqualTo(250);
	}

	@Test
	void payoutBurnsOnlyTheConfiguredTax() {
		assertThat(engine.payoutCents(1000)).isEqualTo(950);
		assertThat(engine.payoutCents(9)).isEqualTo(9); // rounds to no burn at this size
	}

	@Test
	void buyWithoutFundsNeverTouchesTheListing() {
		long id = listBin(ALICE, 100_001);

		assertThat(engine.buy(BOB, id, "Bob").join()).singleElement().extracting(Outcome::key)
				.isEqualTo("ah.not-enough-money");
		assertThat(repository.find(id).join().orElseThrow().status()).isEqualTo(AuctionRepository.ACTIVE);
	}
}
