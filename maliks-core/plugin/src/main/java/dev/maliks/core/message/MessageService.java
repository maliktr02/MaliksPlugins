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
import org.bukkit.plugin.Plugin;

/**
 * MiniMessage tabanlı mesaj servisi.
 *
 * <p>
 * Her modül kendi {@code messages/<locale>.yml} dosyasını kaydeder. Yükleme
 * sırası: paketle gelen {@code en}, paketle gelen yerel dil, veri klasöründeki
 * {@code en}, veri klasöründeki yerel dil. Sonraki her adım öncekini geçersiz
 * kılar.
 */
public final class MessageService implements MaliksMessages {

	private final MiniMessage mini = MiniMessage.miniMessage();
	private final List<Plugin> sources = new CopyOnWriteArrayList<>();
	private final Map<String, String> messages = new ConcurrentHashMap<>();
	private final String locale;

	private volatile Component prefix = Component.empty();

	public MessageService(String locale) {
		this.locale = locale == null || locale.isBlank() ? "tr" : locale.toLowerCase(Locale.ROOT);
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
		messages.clear();
		for (Plugin source : sources) {
			loadBundled(source, "en");
		}
		for (Plugin source : sources) {
			loadBundled(source, locale);
		}
		for (Plugin source : sources) {
			loadOverride(source, "en");
		}
		for (Plugin source : sources) {
			loadOverride(source, locale);
		}
		prefix = deserializePrefix(messages.getOrDefault("prefix", ""));
	}

	@Override
	public Component parse(String miniMessage) {
		if (miniMessage == null || miniMessage.isEmpty()) {
			return Component.empty();
		}
		return mini.deserialize(miniMessage, prefixResolver());
	}

	@Override
	public Component get(String key, Placeholder... placeholders) {
		String template = messages.get(key);
		if (template == null) {
			return Component.text("[eksik mesaj: " + key + "]").color(NamedTextColor.RED);
		}
		List<TagResolver> resolvers = new ArrayList<>(1 + placeholders.length);
		resolvers.add(prefixResolver());
		for (Placeholder placeholder : placeholders) {
			resolvers.add(net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed(placeholder.key(),
					placeholder.value()));
		}
		return mini.deserialize(template, TagResolver.resolver(resolvers));
	}

	@Override
	public Component get(CommandSender audience, String key, Placeholder... placeholders) {
		return get(key, placeholders);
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
		return messages.getOrDefault(key, "");
	}

	private Component deserializePrefix(String rawPrefix) {
		if (rawPrefix == null || rawPrefix.isEmpty()) {
			return Component.empty();
		}
		return mini.deserialize(rawPrefix);
	}

	private TagResolver prefixResolver() {
		return TagResolver.resolver("prefix", Tag.inserting(prefix));
	}

	private void loadBundled(Plugin plugin, String language) {
		String path = "messages/" + language + ".yml";
		try (InputStream stream = plugin.getResource(path)) {
			if (stream == null) {
				return;
			}
			YamlConfiguration configuration = YamlConfiguration
					.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
			collect(configuration);
		} catch (IOException exception) {
			plugin.getLogger().warning("Mesaj dosyası okunamadı (" + path + "): " + exception.getMessage());
		}
	}

	private void loadOverride(Plugin plugin, String language) {
		File file = new File(plugin.getDataFolder(), "messages/" + language + ".yml");
		if (!file.isFile()) {
			return;
		}
		try (InputStream stream = new FileInputStream(file)) {
			YamlConfiguration configuration = YamlConfiguration
					.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
			collect(configuration);
		} catch (IOException exception) {
			plugin.getLogger().warning("Mesaj dosyası okunamadı (" + file.getName() + "): " + exception.getMessage());
		}
	}

	private void collect(YamlConfiguration configuration) {
		for (String key : configuration.getKeys(true)) {
			if (configuration.isConfigurationSection(key)) {
				continue;
			}
			String value = configuration.getString(key);
			if (value != null) {
				messages.put(key, value);
			}
		}
	}
}
