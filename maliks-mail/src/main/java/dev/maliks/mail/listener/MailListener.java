package dev.maliks.mail.listener;

import dev.maliks.mail.MaliksMailPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Greets players with their unread mail count. */
public final class MailListener implements Listener {

	private static final long NOTICE_DELAY_TICKS = 40;

	private final MaliksMailPlugin plugin;

	public MailListener(MaliksMailPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		plugin.api().scheduler().runSyncLater(() -> plugin.notifyUnread(event.getPlayer()), NOTICE_DELAY_TICKS);
	}
}
