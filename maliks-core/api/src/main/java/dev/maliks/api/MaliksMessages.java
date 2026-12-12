package dev.maliks.api;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * MiniMessage tabanlı mesaj servisi.
 *
 * <p>
 * Mesajlar {@code messages/<locale>.yml} dosyalarından yüklenir. Sunucu sahibi
 * aynı dosyayı veri klasörüne koyarak varsayılanları geçersiz kılabilir.
 */
public interface MaliksMessages {

	/** Verilen MiniMessage metnini bileşene çevirir. */
	Component parse(String miniMessage);

	/** Anahtarı, yer tutucularla birlikte bileşene çevirir. */
	Component get(String key, Placeholder... placeholders);

	/**
	 * Hedefin diline göre çözer. Dil desteği eklenene kadar
	 * {@link #get(String, Placeholder...)} ile aynıdır.
	 */
	Component get(CommandSender audience, String key, Placeholder... placeholders);

	/** Çözülmüş mesajı hedefe gönderir. */
	void send(CommandSender audience, String key, Placeholder... placeholders);

	/** Ham (çözülmemiş) mesaj metnini döndürür. */
	String raw(String key);

	/**
	 * Eklentinin jar'ındaki {@code messages/<locale>.yml} dosyasını mevcut mesaj
	 * kümesine ekler.
	 *
	 * <p>
	 * Sunucu sahibi, eklentinin veri klasöründeki aynı dosyayla varsayılanları
	 * geçersiz kılabilir.
	 */
	void register(org.bukkit.plugin.Plugin plugin);

	/** Tüm mesaj kaynaklarını diskten yeniden yükler. */
	void reload();
}
