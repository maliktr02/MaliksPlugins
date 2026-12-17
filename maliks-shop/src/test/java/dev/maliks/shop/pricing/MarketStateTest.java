package dev.maliks.shop.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MarketStateTest {

	@Test
	void unknownItemsStartAtZeroAndTradesAccumulate() {
		MarketState market = new MarketState();

		assertThat(market.net("blocks.stone")).isZero();
		market.apply("blocks.stone", 64, 0);
		market.apply("blocks.stone", 0, 4);
		assertThat(market.net("blocks.stone")).isEqualTo(60);
	}

	@Test
	void countersNeverGoBelowZero() {
		MarketState market = new MarketState();

		market.apply("farming.wheat", 0, 10);
		market.apply("farming.wheat", 0, -5);
		assertThat(market.net("farming.wheat")).isEqualTo(-5);

		market.apply("farming.wheat", -50, -30);
		assertThat(market.net("farming.wheat")).isZero();
	}

	@Test
	void decayPullsTheNetPositionTowardZeroKeepingItsSign() {
		MarketState market = new MarketState();
		market.apply("pos", 100, 0);
		market.apply("neg", 0, 41);

		Map<String, long[]> decayed = market.decay(new BigDecimal("0.5"));

		// 100 * 0.5 = 50 net demand.
		assertThat(decayed.get("pos")).containsExactly(50, 0);
		// -41 * 0.5 rounds down toward zero: -20 net supply.
		assertThat(decayed.get("neg")).containsExactly(0, 20);
	}

	@Test
	void snapshotIsACopyAndLoadReplacesEverything() {
		MarketState market = new MarketState();
		market.apply("a", 5, 1);

		Map<String, long[]> snapshot = market.snapshot();
		snapshot.get("a")[0] = 999;
		assertThat(market.net("a")).isEqualTo(4);

		market.loadAll(Map.of("b", new long[]{7, 2}));
		assertThat(market.net("a")).isZero();
		assertThat(market.net("b")).isEqualTo(5);
	}
}
