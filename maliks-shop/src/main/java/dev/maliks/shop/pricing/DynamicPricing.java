package dev.maliks.shop.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Price movement for dynamic-pricing items.
 *
 * <p>
 * The market tracks one number per item: the net traded amount
 * ({@code boughtUnits - soldUnits}). Buying raises both effective prices and
 * dumping lowers them; because a buy always costs more than a sell and each
 * trade moves the price in the trader's disfavour, the model cannot be farmed
 * for infinite money.
 */
public final class DynamicPricing {

	private DynamicPricing() {
	}

	/**
	 * Effective unit price.
	 *
	 * @param base
	 *            configured base price
	 * @param step
	 *            movement per net unit; {@code ZERO} keeps the base
	 * @param net
	 *            bought units minus sold units, may be negative
	 * @param buySide
	 *            {@code true} for buy prices (rise with demand), {@code false} for
	 *            sell prices (fall with supply)
	 * @param minMultiplier
	 *            lowest allowed multiple of the base
	 * @param maxMultiplier
	 *            highest allowed multiple of the base
	 */
	public static BigDecimal effective(BigDecimal base, BigDecimal step, long net, boolean buySide,
			BigDecimal minMultiplier, BigDecimal maxMultiplier) {
		if (base == null) {
			throw new IllegalArgumentException("base price required");
		}
		BigDecimal value = base;
		if (step != null && step.signum() != 0 && net != 0) {
			BigDecimal movement = step.multiply(BigDecimal.valueOf(net));
			value = buySide ? base.add(movement) : base.subtract(movement);
		}
		BigDecimal floor = base.multiply(minMultiplier);
		BigDecimal ceiling = base.multiply(maxMultiplier);
		if (value.compareTo(floor) < 0) {
			value = floor;
		}
		if (value.compareTo(ceiling) > 0) {
			value = ceiling;
		}
		if (value.signum() < 0) {
			value = BigDecimal.ZERO;
		}
		return value.setScale(2, RoundingMode.HALF_UP);
	}

	/** {@code units} pieces at the given unit price, rounded to cents. */
	public static BigDecimal total(BigDecimal unitPrice, int units) {
		return unitPrice.multiply(BigDecimal.valueOf(units)).setScale(2, RoundingMode.HALF_UP);
	}
}
