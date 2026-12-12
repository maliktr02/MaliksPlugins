package dev.maliks.api;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;

/**
 * MiniMessage-based message service.
 *
 * <p>
 * Messages are loaded from {@code messages/<locale>.yml} files. Server owners
 * can override the defaults by placing the same file in the data folder.
 */
public interface MaliksMessages {

	/** Converts the given MiniMessage text into a component. */
	Component parse(String miniMessage);

	/** Resolves the key into a component together with its placeholders. */
	Component get(String key, Placeholder... placeholders);

	/**
	 * Resolves according to the target's locale. Until locale support is added,
	 * behaves the same as {@link #get(String, Placeholder...)}.
	 */
	Component get(CommandSender audience, String key, Placeholder... placeholders);

	/** Sends the resolved message to the target. */
	void send(CommandSender audience, String key, Placeholder... placeholders);

	/** Returns the raw (unresolved) message text. */
	String raw(String key);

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
