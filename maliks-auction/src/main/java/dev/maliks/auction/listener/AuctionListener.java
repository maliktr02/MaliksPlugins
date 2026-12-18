package dev.maliks.auction.listener;

import dev.maliks.auction.MaliksAuctionPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Reminds players about items waiting at the auction house. */
public final class AuctionListener implements Listener {

	private static final long NOTICE_DELAY_TICKS = 40;

	private final MaliksAuctionPlugin plugin;

	public AuctionListener(MaliksAuctionPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		plugin.api().scheduler().runSyncLater(() -> plugin.notifyPending(event.getPlayer()), NOTICE_DELAY_TICKS);
	}
}
