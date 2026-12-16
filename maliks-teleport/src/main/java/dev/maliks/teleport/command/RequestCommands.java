package dev.maliks.teleport.command;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** Shared helpers for teleport request commands. */
final class RequestCommands {

	private RequestCommands() {
	}

	static UUID resolvePlayerId(String name) {
		Player online = Bukkit.getPlayer(name);
		if (online != null) {
			return online.getUniqueId();
		}
		OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
		return cached == null ? null : cached.getUniqueId();
	}
}
