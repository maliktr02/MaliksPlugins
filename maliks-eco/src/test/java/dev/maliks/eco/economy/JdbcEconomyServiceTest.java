package dev.maliks.eco.economy;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.economy.BalanceChangeEvent;
import dev.maliks.core.common.event.SimpleEventBus;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.eco.api.EconomyService;
import dev.maliks.eco.api.FailureReason;
import dev.maliks.eco.api.TransactionResult;
import dev.maliks.eco.config.EcoSettings;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcEconomyServiceTest {

	private static final BigDecimal STARTING = new BigDecimal("100");

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private JdbcEconomyService economy;
	private final List<BalanceChangeEvent> events = new CopyOnWriteArrayList<>();

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("eco.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("eco", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));

		EcoSettings settings = new EcoSettings("money", "credit", "credits", STARTING, new BigDecimal("1000000"),
				BigDecimal.ONE, 0, 10);
		SimpleEventBus bus = new SimpleEventBus(Runnable::run, Logger.getLogger("EconomyTest"));
		bus.subscribe(BalanceChangeEvent.class, events::add);
		economy = new JdbcEconomyService(storage, settings, bus, Logger.getLogger("EconomyTest"));
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void newAccountStartsWithStartingBalance() {
		UUID player = UUID.randomUUID();
		economy.ensureAccount(player, "money").join();

		assertThat(balanceOf(player)).isEqualByComparingTo(STARTING);
	}

	@Test
	void depositAndWithdrawUpdateBalance() {
		UUID player = UUID.randomUUID();

		TransactionResult deposit = economy.deposit(player, "money", new BigDecimal("25.50"), "test").join();
		TransactionResult withdraw = economy.withdraw(player, "money", new BigDecimal("0.50"), "test").join();

		assertThat(deposit.success()).isTrue();
		assertThat(deposit.balance()).isEqualByComparingTo("125.50");
		assertThat(withdraw.success()).isTrue();
		assertThat(withdraw.balance()).isEqualByComparingTo("125.00");
		assertThat(balanceOf(player)).isEqualByComparingTo("125.00");
	}

	@Test
	void withdrawFailsWhenInsufficient() {
		UUID player = UUID.randomUUID();

		TransactionResult result = economy.withdraw(player, "money", new BigDecimal("500"), "test").join();

		assertThat(result.success()).isFalse();
		assertThat(result.reason()).isEqualTo(FailureReason.INSUFFICIENT_FUNDS);
		assertThat(result.balance()).isEqualByComparingTo(STARTING);
		assertThat(balanceOf(player)).isEqualByComparingTo(STARTING);
	}

	@Test
	void depositRejectsNonPositiveAmounts() {
		UUID player = UUID.randomUUID();

		TransactionResult result = economy.deposit(player, "money", BigDecimal.ZERO, "test").join();

		assertThat(result.success()).isFalse();
		assertThat(result.reason()).isEqualTo(FailureReason.INVALID_AMOUNT);
	}

	@Test
	void transferMovesFundsBetweenAccounts() {
		UUID from = UUID.randomUUID();
		UUID to = UUID.randomUUID();
		economy.ensureAccount(to, "money").join();

		TransactionResult result = economy.transfer(from, to, "money", new BigDecimal("30"), from, "transfer-1").join();

		assertThat(result.success()).isTrue();
		assertThat(balanceOf(from)).isEqualByComparingTo("70");
		assertThat(balanceOf(to)).isEqualByComparingTo("130");
	}

	@Test
	void transferIsIdempotent() {
		UUID from = UUID.randomUUID();
		UUID to = UUID.randomUUID();

		economy.transfer(from, to, "money", new BigDecimal("30"), from, "same-key").join();
		TransactionResult second = economy.transfer(from, to, "money", new BigDecimal("30"), from, "same-key").join();

		assertThat(second.success()).isFalse();
		assertThat(second.reason()).isEqualTo(FailureReason.DUPLICATE_OPERATION);
		assertThat(balanceOf(from)).isEqualByComparingTo("70");
		assertThat(balanceOf(to)).isEqualByComparingTo("130");
	}

	@Test
	void transferToSelfIsRejected() {
		UUID player = UUID.randomUUID();

		TransactionResult result = economy.transfer(player, player, "money", BigDecimal.ONE, player, "self").join();

		assertThat(result.reason()).isEqualTo(FailureReason.SELF_TRANSFER);
		assertThat(balanceOf(player)).isEqualByComparingTo(STARTING);
	}

	@Test
	void concurrentWithdrawalsCannotOverdraw() {
		UUID player = UUID.randomUUID();
		balanceOf(player);

		List<java.util.concurrent.CompletableFuture<TransactionResult>> futures = new ArrayList<>();
		for (int index = 0; index < 20; index++) {
			futures.add(economy.withdraw(player, "money", BigDecimal.TEN, "race"));
		}

		long successes = futures.stream().map(java.util.concurrent.CompletableFuture::join)
				.filter(TransactionResult::success).count();

		assertThat(successes).isEqualTo(10);
		assertThat(balanceOf(player)).isEqualByComparingTo("0");
	}

	@Test
	void publishesBalanceChangeEvents() {
		UUID player = UUID.randomUUID();
		economy.deposit(player, "money", new BigDecimal("10"), "test").join();

		assertThat(events).anyMatch(event -> event.uuid().equals(player) && event.newBalance().compareTo(STARTING) > 0);
	}

	@Test
	void topReturnsRichestFirst() {
		UUID rich = UUID.randomUUID();
		UUID poor = UUID.randomUUID();
		economy.deposit(rich, "money", new BigDecimal("1000"), "test").join();
		economy.deposit(poor, "money", new BigDecimal("5"), "test").join();

		List<EconomyService.BalanceEntry> top = economy.top("money", 10).join();

		assertThat(top).isNotEmpty();
		assertThat(top.get(0).uuid()).isEqualTo(rich);
	}

	@Test
	void historyRecordsTransactions() {
		UUID player = UUID.randomUUID();
		economy.deposit(player, "money", new BigDecimal("15"), "test").join();

		List<EconomyService.TransactionRecord> history = economy.history(player, "money", 10).join();

		assertThat(history).hasSize(1);
		assertThat(history.get(0).type()).isEqualTo("deposit");
		assertThat(history.get(0).balanceAfter()).isEqualByComparingTo("115");
	}

	@Test
	void setRejectsNegativeAmounts() {
		UUID player = UUID.randomUUID();

		TransactionResult result = economy.set(player, "money", new BigDecimal("-5"), "test").join();

		assertThat(result.success()).isFalse();
		assertThat(result.reason()).isEqualTo(FailureReason.INVALID_AMOUNT);
		assertThat(balanceOf(player)).isEqualByComparingTo(STARTING);
	}

	@Test
	void depositRejectsAmountsAboveMaxBalance() {
		UUID player = UUID.randomUUID();
		economy.ensureAccount(player, "money").join();

		TransactionResult result = economy.deposit(player, "money", new BigDecimal("1000000"), "test").join();

		assertThat(result.success()).isFalse();
		assertThat(result.reason()).isEqualTo(FailureReason.LIMIT_EXCEEDED);
		assertThat(balanceOf(player)).isEqualByComparingTo(STARTING);
	}

	private BigDecimal balanceOf(UUID player) {
		economy.ensureAccount(player, "money").join();
		return economy.balance(player, "money").join();
	}
}
