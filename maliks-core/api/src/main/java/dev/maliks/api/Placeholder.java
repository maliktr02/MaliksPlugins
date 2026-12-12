package dev.maliks.api;

import java.util.Objects;

/**
 * MiniMessage şablonlarında kullanılan güvenli yer tutucu.
 *
 * <p>
 * Değer her zaman düz metin olarak yerleştirilir; oyuncu adı gibi kullanıcı
 * girdileri MiniMessage etiketi olarak yorumlanmaz.
 */
public record Placeholder(String key, String value) {

	public Placeholder {
		Objects.requireNonNull(key, "key");
		Objects.requireNonNull(value, "value");
	}

	public static Placeholder of(String key, Object value) {
		return new Placeholder(key, String.valueOf(value));
	}
}
