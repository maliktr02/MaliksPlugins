package dev.maliks.core.message;

import dev.maliks.api.MaliksMessages;
import dev.maliks.api.Placeholder;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * MiniMessage-based message service with per-player locales.
 *
 * <p>
 * Every module registers its own {@code messages/<locale>.yml} files. For each
 * locale the load order is: bundled file, then the data-folder override. A key
 * that is missing in a locale falls back to the default locale and then to
 * {@code en_us}, so a partially translated file never shows a placeholder.
 *
 * <p>
 * The default locale is used for the console and for anything that does not
 * carry a locale. Players are resolved through their client locale when
 * {@code messages.player-locale} is enabled.
 */
public final class MessageService implements MaliksMessages {

	/** Every bundled locale, in the order the documentation lists them. */
	public static final List<String> SUPPORTED = List.of("en_us", "tr_tr", "es_es", "de_de", "pt_br", "ru_ru", "fr_fr",
			"pl_pl", "zh_cn", "it_it", "nl_nl", "uk_ua", "ko_kr", "ja_jp", "id_id", "vi_vn", "cs_cz", "hu_hu", "sv_se",
			"da_dk", "no_no", "fi_fi", "ro_ro", "el_gr", "ar_sa", "fa_ir", "th_th", "hi_in", "bg_bg", "hr_hr", "he_il");

	/** Locale used when a translation is missing everywhere else. */
	private static final String FALLBACK = "en_us";

	/**
	 * Language-only aliases. A client that sends {@code pt} or {@code zh} gets the
	 * regional variant the suite actually ships.
	 */
	private static final Map<String, String> LANGUAGE_ALIASES = Map.ofEntries(Map.entry("en", "en_us"),
			Map.entry("tr", "tr_tr"), Map.entry("es", "es_es"), Map.entry("de", "de_de"), Map.entry("pt", "pt_br"),
			Map.entry("ru", "ru_ru"), Map.entry("fr", "fr_fr"), Map.entry("pl", "pl_pl"), Map.entry("zh", "zh_cn"),
			Map.entry("it", "it_it"), Map.entry("nl", "nl_nl"), Map.entry("uk", "uk_ua"), Map.entry("ko", "ko_kr"),
			Map.entry("ja", "ja_jp"), Map.entry("id", "id_id"), Map.entry("vi", "vi_vn"), Map.entry("cs", "cs_cz"),
			Map.entry("hu", "hu_hu"), Map.entry("sv", "sv_se"), Map.entry("da", "da_dk"), Map.entry("no", "no_no"),
			Map.entry("nb", "no_no"), Map.entry("nn", "no_no"), Map.entry("fi", "fi_fi"), Map.entry("ro", "ro_ro"),
			Map.entry("el", "el_gr"), Map.entry("ar", "ar_sa"), Map.entry("fa", "fa_ir"), Map.entry("th", "th_th"),
			Map.entry("hi", "hi_in"), Map.entry("bg", "bg_bg"), Map.entry("hr", "hr_hr"), Map.entry("he", "he_il"),
			Map.entry("iw", "he_il"));

	private final MiniMessage mini = MiniMessage.miniMessage();
	private final List<Plugin> sources = new CopyOnWriteArrayList<>();
	private final Map<String, Map<String, String>> bundles = new ConcurrentHashMap<>();
	private final Map<String, Component> prefixes = new ConcurrentHashMap<>();

	private volatile String defaultLocale;
	private volatile boolean playerLocale;

	public MessageService(String locale, boolean playerLocale) {
		this.playerLocale = playerLocale;
		this.defaultLocale = normalize(locale);
		reload();
	}

	@Override
	public void register(Plugin plugin) {
		if (plugin == null) {
			return;
		}
		if (!sources.contains(plugin)) {
			sources.add(plugin);
		}
		reload();
	}

	@Override
	public void reload() {
		bundles.clear();
		prefixes.clear();
		for (String locale : SUPPORTED) {
			Map<String, String> messages = new ConcurrentHashMap<>();
			for (Plugin source : sources) {
				load(source, "messages/" + locale + ".yml", messages);
			}
			for (Plugin source : sources) {
				load(source, "messages/" + locale + ".yml", messages, true);
			}
			bundles.put(locale, messages);
		}
	}

	/**
	 * Applies a new default locale and per-player setting without restarting.
	 *
	 * @return {@code true} when something changed
	 */
	public boolean configure(String locale, boolean playerLocale) {
		String normalized = normalize(locale);
		boolean changed = !normalized.equals(defaultLocale) || playerLocale != this.playerLocale;
		this.defaultLocale = normalized;
		this.playerLocale = playerLocale;
		return changed;
	}

	@Override
	public Component parse(String miniMessage) {
		if (miniMessage == null || miniMessage.isEmpty()) {
			return Component.empty();
		}
		return mini.deserialize(miniMessage, prefixResolver(defaultLocale));
	}

	@Override
	public Component get(String key, Placeholder... placeholders) {
		return get(defaultLocale, key, placeholders);
	}

	@Override
	public Component get(CommandSender audience, String key, Placeholder... placeholders) {
		return get(resolveLocale(audience), key, placeholders);
	}

	@Override
	public Component get(String locale, String key, Placeholder... placeholders) {
		String resolved = normalize(locale);
		String template = template(resolved, key);
		if (template == null) {
			return Component.text("[missing message: " + key + "]").color(NamedTextColor.RED);
		}
		List<TagResolver> resolvers = new ArrayList<>(1 + placeholders.length);
		resolvers.add(prefixResolver(resolved));
		for (Placeholder placeholder : placeholders) {
			resolvers.add(net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed(placeholder.key(),
					placeholder.value()));
		}
		return mini.deserialize(template, TagResolver.resolver(resolvers));
	}

	@Override
	public void send(CommandSender audience, String key, Placeholder... placeholders) {
		if (audience == null) {
			return;
		}
		audience.sendMessage(get(audience, key, placeholders));
	}

	@Override
	public String raw(String key) {
		return raw(defaultLocale, key);
	}

	@Override
	public String raw(CommandSender audience, String key) {
		return raw(resolveLocale(audience), key);
	}

	@Override
	public String raw(String locale, String key) {
		String template = template(normalize(locale), key);
		return template == null ? "" : template;
	}

	@Override
	public String defaultLocale() {
		return defaultLocale;
	}

	@Override
	public List<String> locales() {
		return SUPPORTED;
	}

	@Override
	public String resolveLocale(CommandSender audience) {
		if (playerLocale && audience instanceof Player player) {
			return normalize(player.locale().toString());
		}
		return defaultLocale;
	}

	/**
	 * Normalizes a locale tag into one of {@link #SUPPORTED}.
	 *
	 * <p>
	 * Accepts {@code en}, {@code EN_us}, {@code pt-BR}, {@code zh_hans_cn} and
	 * anything else that starts with a language the suite ships.
	 */
	public static String normalize(String tag) {
		if (tag == null || tag.isBlank()) {
			return FALLBACK;
		}
		String cleaned = tag.trim().toLowerCase(Locale.ROOT).replace('-', '_');
		int modifier = cleaned.indexOf('#');
		if (modifier >= 0) {
			cleaned = cleaned.substring(0, modifier);
		}
		if (SUPPORTED.contains(cleaned)) {
			return cleaned;
		}
		String[] parts = cleaned.split("_");
		String language = parts[0];
		String alias = LANGUAGE_ALIASES.get(language);
		if (parts.length >= 2 && parts[1].length() == 2) {
			String candidate = language + "_" + parts[1];
			if (SUPPORTED.contains(candidate)) {
				return candidate;
			}
			String regional = LANGUAGE_ALIASES.get(language);
			if (regional != null) {
				return regional;
			}
		}
		if (alias != null) {
			return alias;
		}
		for (String supported : SUPPORTED) {
			if (supported.startsWith(language + "_")) {
				return supported;
			}
		}
		return FALLBACK;
	}

	/** Resolves the template through the locale chain. */
	private String template(String locale, String key) {
		String value = lookup(locale, key);
		if (value != null) {
			return value;
		}
		String language = languageOf(locale);
		if (!language.equals(locale)) {
			value = lookup(language, key);
			if (value != null) {
				return value;
			}
		}
		if (!locale.equals(defaultLocale)) {
			value = lookup(defaultLocale, key);
			if (value != null) {
				return value;
			}
		}
		if (!locale.equals(FALLBACK)) {
			value = lookup(FALLBACK, key);
			if (value != null) {
				return value;
			}
		}
		return null;
	}

	private String lookup(String locale, String key) {
		Map<String, String> messages = bundles.get(locale);
		return messages == null ? null : messages.get(key);
	}

	private static String languageOf(String locale) {
		int separator = locale.indexOf('_');
		return separator < 0 ? locale : locale.substring(0, separator);
	}

	private TagResolver prefixResolver(String locale) {
		Component prefix = prefixes.computeIfAbsent(locale, key -> {
			String raw = template(locale, "prefix");
			return raw == null || raw.isEmpty() ? Component.empty() : mini.deserialize(raw);
		});
		return TagResolver.resolver("prefix", Tag.inserting(prefix));
	}

	private void load(Plugin plugin, String path, Map<String, String> target) {
		load(plugin, path, target, false);
	}

	private void load(Plugin plugin, String path, Map<String, String> target, boolean override) {
		InputStream stream = null;
		try {
			if (override) {
				File file = new File(plugin.getDataFolder(), path);
				if (file.isFile()) {
					stream = new FileInputStream(file);
				}
			} else {
				stream = plugin.getResource(path);
			}
			if (stream == null) {
				return;
			}
			YamlConfiguration configuration = YamlConfiguration
					.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
			collect(configuration, target);
		} catch (IOException exception) {
			plugin.getLogger().warning("Could not read message file (" + path + "): " + exception.getMessage());
		} finally {
			if (stream != null) {
				try {
					stream.close();
				} catch (IOException ignored) {
					// Nothing useful can be done about a failed close on a resource stream.
				}
			}
		}
	}

	private static void collect(YamlConfiguration configuration, Map<String, String> target) {
		for (String key : configuration.getKeys(true)) {
			if (configuration.isConfigurationSection(key)) {
				continue;
			}
			String value = configuration.getString(key);
			if (value != null) {
				target.put(key, value);
			}
		}
	}
}
