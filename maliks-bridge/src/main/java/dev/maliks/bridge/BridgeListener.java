package dev.maliks.bridge;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** Chat capture for the optional relay; runs off the main thread. */
public final class BridgeListener implements Listener {

	private final MaliksBridgePlugin plugin;

	public BridgeListener(MaliksBridgePlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onChat(AsyncChatEvent event) {
		String message = PlainTextComponentSerializer.plainText().serialize(event.message());
		plugin.feeds().onChat(event.getPlayer(), message);
	}
}
