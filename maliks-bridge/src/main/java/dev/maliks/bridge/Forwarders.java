package dev.maliks.bridge;

import dev.maliks.bridge.discord.DiscordSrvForwarder;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Chooses the Discord forwarder for the current server state. */
public final class Forwarders {

	private Forwarders() {
	}

	/**
	 * DiscordSRV-backed when DiscordSRV is installed and enabled (and its API links
	 * cleanly), the silent no-op sink otherwise.
	 */
	public static DiscordForwarder create(String channelName, JavaPlugin plugin) {
		Plugin discordSrv = Bukkit.getPluginManager().getPlugin("DiscordSRV");
		if (discordSrv == null || !discordSrv.isEnabled()) {
			return new NoopForwarder();
		}
		try {
			return new DiscordSrvForwarder(channelName, plugin.getLogger());
		} catch (Throwable error) { // NoClassDefFoundError on an API mismatch
			plugin.getLogger().log(Level.WARNING,
					"DiscordSRV is installed but its API could not be used; feeds stay off.", error);
			return new NoopForwarder();
		}
	}
}
