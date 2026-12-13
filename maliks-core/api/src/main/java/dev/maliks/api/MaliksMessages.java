package dev.maliks.api;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * MiniMessage-based message service.
 *
 * <p>
 * Messages are loaded from {@code messages/<locale>.yml} files. Server owners
 * can override the defaults by placing the same file in the data folder.
 *
 * <p>
 * MaliksPlugins ships the following locales: {@code en_us}, {@code tr_tr},
 * {@code es_es}, {@code de_de}, {@code pt_br}, {@code ru_ru}, {@code fr_fr},
 * {@code pl_pl}, {@code zh_cn}, {@code it_it}, {@code nl_nl}, {@code uk_ua},
 * {@code ko_kr}, {@code ja_jp}, {@code id_id}, {@code vi_vn}, {@code cs_cz},
 * {@code hu_hu}, {@code sv_se}, {@code da_dk}, {@code no_no}, {@code fi_fi},
 * {@code ro_ro}, {@code el_gr}, {@code ar_sa}, {@code fa_ir}, {@code th_th},
 * {@code hi_in}, {@code bg_bg}, {@code hr_hr} and {@code he_il}. A missing
 * translation falls back to the default locale and then to {@code en_us}.
 */
public interface MaliksMessages {

	/** Converts the given MiniMessage text into a component. */
	Component parse(String miniMessage);

	/** Resolves the key in the default locale. */
	Component get(String key, Placeholder... placeholders);

	/**
	 * Resolves the key in the target's locale. Players use their client locale when
	 * {@code messages.player-locale} is enabled; everything else uses the default
	 * locale.
	 */
	Component get(CommandSender audience, String key, Placeholder... placeholders);

	/** Resolves the key in an explicit locale, e.g. {@code tr_tr}. */
	Component get(String locale, String key, Placeholder... placeholders);

	/** Sends the resolved message to the target. */
	void send(CommandSender audience, String key, Placeholder... placeholders);

	/** Returns the raw (unresolved) text in the default locale. */
	String raw(String key);

	/** Returns the raw (unresolved) text in the target's locale. */
	String raw(CommandSender audience, String key);

	/** Returns the raw (unresolved) text in an explicit locale. */
	String raw(String locale, String key);

	/** The locale used for console output and for missing translations. */
	String defaultLocale();

	/** Every bundled locale, in the order the documentation lists them. */
	java.util.List<String> locales();

	/**
	 * Resolves the locale that applies to the target, without loading messages.
	 */
	String resolveLocale(CommandSender audience);

	/**
	 * Adds the {@code messages/<locale>.yml} file from the plugin's jar to the
	 * current message set.
	 *
	 * <p>
	 * Server owners can override the defaults with the same file in the plugin's
	 * data folder.
	 */
	void register(org.bukkit.plugin.Plugin plugin);

	/** Reloads all message sources from disk. */
	void reload();
}
