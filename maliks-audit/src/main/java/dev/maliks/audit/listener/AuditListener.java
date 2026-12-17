package dev.maliks.audit.listener;

import dev.maliks.api.audit.AuditEvent;
import dev.maliks.api.audit.AuditType;
import dev.maliks.audit.config.AuditSettings;
import dev.maliks.audit.log.AuditRecorder;
import dev.maliks.audit.log.BlockChange;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.PlayerInventory;

/** Records the configured Bukkit events into {@link AuditRecorder}. */
public final class AuditListener implements Listener {

	/** Inventory types whose opening is logged as a container event. */
	private static final Set<InventoryType> CONTAINERS = EnumSet.of(InventoryType.CHEST, InventoryType.BARREL,
			InventoryType.HOPPER, InventoryType.SHULKER_BOX);

	private final AuditRecorder recorder;
	private final Supplier<AuditSettings> settings;

	public AuditListener(AuditRecorder recorder, Supplier<AuditSettings> settings) {
		this.recorder = recorder;
		this.settings = settings;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockBreak(BlockBreakEvent event) {
		if (!settings.get().logs(AuditType.BLOCK_BREAK)) {
			return;
		}
		recordBlock(event.getBlock().getLocation(), BlockChange.BREAK, event.getBlock().getType().name(),
				event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onBlockPlace(BlockPlaceEvent event) {
		if (!settings.get().logs(AuditType.BLOCK_PLACE)) {
			return;
		}
		recordBlock(event.getBlock().getLocation(), BlockChange.PLACE, event.getBlock().getType().name(),
				event.getPlayer());
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onChat(AsyncChatEvent event) {
		if (!settings.get().logs(AuditType.CHAT)) {
			return;
		}
		String message = PlainTextComponentSerializer.plainText().serialize(event.message());
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.CHAT, "message",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(), message));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onCommand(PlayerCommandPreprocessEvent event) {
		if (!settings.get().logs(AuditType.COMMAND)) {
			return;
		}
		String command = event.getMessage().startsWith("/") ? event.getMessage().substring(1) : event.getMessage();
		int space = command.indexOf(' ');
		String name = space < 0 ? command : command.substring(0, space);
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.COMMAND, "command",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(), command).targeting(name));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onInventoryOpen(org.bukkit.event.inventory.InventoryOpenEvent event) {
		Inventory inventory = event.getInventory();
		if (!CONTAINERS.contains(inventory.getType()) || inventory.getLocation() == null
				|| inventory instanceof PlayerInventory) {
			return;
		}
		if (!settings.get().logs(AuditType.CONTAINER)) {
			return;
		}
		Location location = inventory.getLocation();
		recorder.record(AuditEvent
				.player(System.currentTimeMillis(), AuditType.CONTAINER, "open", event.getPlayer().getUniqueId(),
						event.getPlayer().getName(), null)
				.targeting(inventory.getType().name().toLowerCase(Locale.ROOT))
				.at(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ()));
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onDeath(PlayerDeathEvent event) {
		if (!settings.get().logs(AuditType.DEATH)) {
			return;
		}
		var player = event.getEntity();
		var killer = player.getKiller();
		String killerName = killer == null ? null : killer.getName();
		AuditEvent audit = AuditEvent.player(System.currentTimeMillis(), AuditType.DEATH, "death", player.getUniqueId(),
				player.getName(), killerName == null ? null : "killed by " + killerName).targeting(killerName);
		Location location = player.getLocation();
		if (location.getWorld() != null) {
			audit = audit.at(location.getWorld().getName(), location.getBlockX(), location.getBlockY(),
					location.getBlockZ());
		}
		recorder.record(audit);
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onJoin(PlayerJoinEvent event) {
		if (!settings.get().logs(AuditType.SESSION)) {
			return;
		}
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.SESSION, "join",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(), null));
	}

	@EventHandler(priority = EventPriority.MONITOR)
	public void onQuit(PlayerQuitEvent event) {
		if (!settings.get().logs(AuditType.SESSION)) {
			return;
		}
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.SESSION, "quit",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(), null));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onTeleport(PlayerTeleportEvent event) {
		if (event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN || !settings.get().logs(AuditType.TELEPORT)) {
			return;
		}
		Location to = event.getTo();
		String details = to == null || to.getWorld() == null
				? "cause=" + event.getCause()
				: "cause=" + event.getCause() + " to " + to.getWorld().getName() + " " + to.getBlockX() + " "
						+ to.getBlockY() + " " + to.getBlockZ();
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.TELEPORT, "teleport",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(), details));
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onGameMode(PlayerGameModeChangeEvent event) {
		if (!settings.get().logs(AuditType.GAME_MODE)) {
			return;
		}
		recorder.record(AuditEvent.player(System.currentTimeMillis(), AuditType.GAME_MODE, "change",
				event.getPlayer().getUniqueId(), event.getPlayer().getName(),
				event.getPlayer().getGameMode() + " -> " + event.getNewGameMode()));
	}

	private void recordBlock(Location location, String action, String material, org.bukkit.entity.Player player) {
		if (location.getWorld() == null) {
			return;
		}
		recorder.recordBlock(new BlockChange(System.currentTimeMillis(), player.getUniqueId(), player.getName(),
				location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ(), action,
				material));
	}
}
