package dev.maliks.eco.util;

import dev.maliks.eco.config.EcoSettings;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Para miktarlarını sunucu ayarlarına göre biçimlendirir. */
public final class EcoFormat {

	private final EcoSettings settings;
	private final DecimalFormat format;

	public EcoFormat(EcoSettings settings) {
		this.settings = settings;
		DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
		symbols.setGroupingSeparator('.');
		symbols.setDecimalSeparator(',');
		this.format = new DecimalFormat("#,##0.00", symbols);
	}

	/** {@code 1.234,50 kredi} biçiminde döndürür. */
	public String amount(BigDecimal value) {
		BigDecimal normalized = value == null ? BigDecimal.ZERO : value.setScale(2, RoundingMode.DOWN);
		return format.format(normalized) + " " + settings.displayNamePlural();
	}

	/** Yalnızca sayısal kısım. */
	public String number(BigDecimal value) {
		return format.format(value == null ? BigDecimal.ZERO : value);
	}
}
