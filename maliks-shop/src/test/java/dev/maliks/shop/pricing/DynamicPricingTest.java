package dev.maliks.shop.pricing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DynamicPricingTest {

	private static final BigDecimal BASE = new BigDecimal("10.00");
	private static final BigDecimal STEP = new BigDecimal("0.01");
	private static final BigDecimal MIN = new BigDecimal("0.25");
	private static final BigDecimal MAX = new BigDecimal("4.0");

	@Test
	void staticStepKeepsTheBasePrice() {
		assertThat(DynamicPricing.effective(BASE, BigDecimal.ZERO, 10_000, true, MIN, MAX))
				.isEqualByComparingTo("10.00");
	}

	@Test
	void buyPricesRiseAndSellPricesFallWithDemand() {
		BigDecimal buy = DynamicPricing.effective(BASE, STEP, 100, true, MIN, MAX);
		BigDecimal sell = DynamicPricing.effective(BASE, STEP, 100, false, MIN, MAX);

		assertThat(buy).isEqualByComparingTo("11.00");
		assertThat(sell).isEqualByComparingTo("9.00");
	}

	@Test
	void negativeNetMovesPricesTheOtherWay() {
		BigDecimal buy = DynamicPricing.effective(BASE, STEP, -200, true, MIN, MAX);
		BigDecimal sell = DynamicPricing.effective(BASE, STEP, -200, false, MIN, MAX);

		assertThat(buy).isEqualByComparingTo("8.00");
		assertThat(sell).isEqualByComparingTo("12.00");
	}

	@Test
	void clampsKeepPricesInsideTheBand() {
		assertThat(DynamicPricing.effective(BASE, STEP, 1_000_000, true, MIN, MAX)).isEqualByComparingTo("40.00");
		assertThat(DynamicPricing.effective(BASE, STEP, -1_000_000, true, MIN, MAX)).isEqualByComparingTo("2.50");
	}

	@Test
	void sellFloorNeverGoesBelowZero() {
		// min-multiplier 0 lets the clamp reach zero for a tiny base price.
		assertThat(DynamicPricing.effective(new BigDecimal("0.01"), STEP, -1_000_000, true, BigDecimal.ZERO, MAX))
				.isEqualByComparingTo("0.00");
	}

	@Test
	void totalRoundsToCents() {
		assertThat(DynamicPricing.total(new BigDecimal("1.995"), 3)).isEqualByComparingTo("5.99");
		assertThat(DynamicPricing.total(new BigDecimal("2.00"), 64)).isEqualByComparingTo("128.00");
	}
}
