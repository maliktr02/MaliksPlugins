package dev.maliks.chat.config;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable view of {@code config.yml}.
 */
public final class ChatSettings {

	/** Fallback line used when a channel ships without a usable format. */
	public static final String FALLBACK_FORMAT = "<white><player></white>: <message>";

	/** One chat channel. */
	public record Channel(String id, String display, String plainDisplay, String format,
			Map<String, String> groupFormats, int radius, boolean isDefault) {

		/** The format for a group, falling back to the channel default. */
		public String formatFor(String group) {
			String override = group == null ? null : groupFormats.get(group.toLowerCase(Locale.ROOT));
			return override == null || override.isBlank() ? format : override;
		}

		/** The talk/listen permission node of this channel. */
		public String permission() {
			return "maliks.chat.channel." + id;
		}
	}

	/** @Name mention feedback. */
	public record Mentions(boolean enabled, String sound, double volume, double pitch) {
	}

	private final Map<String, Channel> channels;
	private final String defaultChannel;
	private final Mentions mentions;

	private ChatSettings(Map<String, Channel> channels, String defaultChannel, Mentions mentions) {
		this.channels = Map.copyOf(channels);
		this.defaultChannel = defaultChannel;
		this.mentions = mentions;
	}

	/** Reads, validates and clamps the module configuration. */
	public static ChatSettings load(ConfigurationSection config) {
		Map<String, Channel> channels = new LinkedHashMap<>();
		ConfigurationSection section = config.getConfigurationSection("channels");
		if (section != null) {
			for (String rawId : section.getKeys(false)) {
				parseChannel(section, rawId).ifPresent(channel -> channels.put(channel.id(), channel));
			}
		}
		if (channels.isEmpty()) {
			Channel global = new Channel("global", "<aqua>Global</aqua>", "Global", FALLBACK_FORMAT, Map.of(), 0, true);
			channels.put(global.id(), global);
		}

		String requested = config.getString("default-channel", "global").toLowerCase(Locale.ROOT);
		String fallback = channels.keySet().iterator().next();
		String defaultChannel = channels.containsKey(requested) ? requested : fallback;
		if (channels.values().stream().noneMatch(Channel::isDefault)) {
			Channel current = channels.get(defaultChannel);
			channels.put(current.id(), withDefault(current, true));
		}

		Mentions mentions = new Mentions(config.getBoolean("mentions.enabled", true),
				config.getString("mentions.sound", "entity.experience_orb.pickup"),
				clamp(config.getDouble("mentions.volume", 0.6), 0, 1),
				clamp(config.getDouble("mentions.pitch", 1.4), 0.5, 2));
		return new ChatSettings(channels, defaultChannel, mentions);
	}

	private static Optional<Channel> parseChannel(ConfigurationSection section, String rawId) {
		String id = rawId.toLowerCase(Locale.ROOT);
		if (!id.matches("[a-z0-9_-]{1,16}")) {
			return Optional.empty();
		}
		ConfigurationSection channel = section.getConfigurationSection(rawId);
		if (channel == null) {
			return Optional.empty();
		}
		String display = channel.getString("display", id);
		String format = channel.getString("format", FALLBACK_FORMAT);
		if (format == null || format.isBlank()) {
			format = FALLBACK_FORMAT;
		}
		Map<String, String> groupFormats = new LinkedHashMap<>();
		ConfigurationSection groups = channel.getConfigurationSection("group-formats");
		if (groups != null) {
			for (String group : groups.getKeys(false)) {
				String value = groups.getString(group);
				if (value != null && !value.isBlank()) {
					groupFormats.put(group.toLowerCase(Locale.ROOT), value);
				}
			}
		}
		int radius = (int) clamp(channel.getLong("radius", 0), 0, 512);
		boolean isDefault = channel.getBoolean("default", false);
		return Optional
				.of(new Channel(id, display, plain(display), format, Map.copyOf(groupFormats), radius, isDefault));
	}

	private static Channel withDefault(Channel channel, boolean isDefault) {
		return new Channel(channel.id(), channel.display(), channel.plainDisplay(), channel.format(),
				channel.groupFormats(), channel.radius(), isDefault);
	}

	/** The display text without colors or tags, for placeholder-safe messages. */
	static String plain(String miniMessage) {
		Component parsed = MiniMessage.miniMessage().deserialize(miniMessage);
		return PlainTextComponentSerializer.plainText().serialize(parsed);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	public Map<String, Channel> channels() {
		return channels;
	}

	public Optional<Channel> channel(String id) {
		return id == null ? Optional.empty() : Optional.ofNullable(channels.get(id.toLowerCase(Locale.ROOT)));
	}

	public Channel defaultChannel() {
		return channels.get(defaultChannel);
	}

	public Mentions mentions() {
		return mentions;
	}
}
