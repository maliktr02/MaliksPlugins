package dev.maliks.eco.util;

import dev.maliks.eco.config.EcoSettings;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats monetary amounts according to the server configuration. */
public final class EcoFormat {

	private final EcoSettings settings;
	private final DecimalFormat format;

	public EcoFormat(EcoSettings settings) {
		this.settings = settings;
		DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
		symbols.setGroupingSeparator(',');
		symbols.setDecimalSeparator('.');
		this.format = new DecimalFormat("#,##0.00", symbols);
	}

	/** Returns a value such as {@code 1,234.50 credits}. */
	public String amount(BigDecimal value) {
		BigDecimal normalized = value == null ? BigDecimal.ZERO : value.setScale(2, RoundingMode.DOWN);
		return format.format(normalized) + " " + settings.displayNamePlural();
	}

	/** Numeric part only. */
	public String number(BigDecimal value) {
		return format.format(value == null ? BigDecimal.ZERO : value);
	}
}
