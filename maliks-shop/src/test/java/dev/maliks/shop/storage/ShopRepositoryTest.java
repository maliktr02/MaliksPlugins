package dev.maliks.shop.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShopRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private ShopRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("shop.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("shop", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new ShopRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void marketAdjustmentInsertsThenAccumulates() {
		repository.adjustMarket("blocks.stone", 64, 0).join();
		repository.adjustMarket("blocks.stone", 0, 10).join();
		repository.adjustMarket("farming.wheat", 5, 0).join();

		Map<String, long[]> market = repository.loadMarket().join();

		assertThat(market.keySet()).containsExactlyInAnyOrder("blocks.stone", "farming.wheat");
		assertThat(market.get("blocks.stone")).containsExactly(64, 10);
		assertThat(market.get("farming.wheat")).containsExactly(5, 0);
	}

	@Test
	void replaceMarketWritesDecayedCounters() {
		repository.adjustMarket("blocks.stone", 100, 0).join();

		repository.replaceMarket(Map.of("blocks.stone", new long[]{50, 0})).join();

		assertThat(repository.loadMarket().join().get("blocks.stone")).containsExactly(50, 0);
	}

	@Test
	void clearMarketRemovesOneOrAllItems() {
		repository.adjustMarket("a.one", 1, 0).join();
		repository.adjustMarket("a.two", 2, 0).join();

		repository.clearMarket("a.one").join();
		assertThat(repository.loadMarket().join().keySet()).containsExactly("a.two");

		repository.clearMarket(null).join();
		assertThat(repository.loadMarket().join()).isEmpty();
	}

	@Test
	void purchasesAccumulatePerPlayerAndPeriod() {
		UUID player = UUID.randomUUID();
		repository.addPurchase(player, "blocks.stone", "d20261217", 16).join();
		repository.addPurchase(player, "blocks.stone", "d20261217", 4).join();
		repository.addPurchase(player, "blocks.stone", "d20261218", 64).join();

		assertThat(repository.loadPurchases(player, "d20261217").join()).containsEntry("blocks.stone", 20);
		assertThat(repository.loadPurchases(player, "d20261218").join()).containsEntry("blocks.stone", 64);
		assertThat(repository.loadPurchases(UUID.randomUUID(), "d20261217").join()).isEmpty();
	}

	@Test
	void clearPurchasesRemovesOneOrAllItems() {
		UUID player = UUID.randomUUID();
		repository.addPurchase(player, "blocks.stone", "all", 5).join();
		repository.addPurchase(player, "farming.wheat", "all", 7).join();

		repository.clearPurchases(player, "blocks.stone").join();
		assertThat(repository.loadPurchases(player, "all").join()).containsOnlyKeys("farming.wheat");

		repository.clearPurchases(player, null).join();
		assertThat(repository.loadPurchases(player, "all").join()).isEmpty();
	}

	@Test
	void formatRoundsToCentsWithTheSymbol() {
		assertThat(ShopRepository.format(new BigDecimal("1.005"), "$")).isEqualTo("$1.01");
		assertThat(ShopRepository.format(new BigDecimal("12"), "₺")).isEqualTo("₺12.00");
	}
}
