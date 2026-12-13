package dev.maliks.ac.listener;

import dev.maliks.ac.MaliksAcPlugin;
import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.config.AcSettings;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Horizontal movement check.
 *
 * <p>
 * The check measures the horizontal distance of a single move event and only
 * flags a player after several consecutive overspeed moves. One fast move is
 * normal: knockback, ice, slime blocks, pistons and elytra all create it, and
 * those cases are excluded before the tracker sees the move.
 */
public final class MovementListener implements Listener {

	private final MaliksAcPlugin plugin;

	public MovementListener(MaliksAcPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onTeleport(PlayerTeleportEvent event) {
		plugin.markTeleport(event.getPlayer().getUniqueId());
	}

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onMove(PlayerMoveEvent event) {
		AcSettings settings = plugin.settings();
		AcSettings.SpeedSettings speed = settings.speed();
		if (!settings.enabled() || !speed.enabled()) {
			return;
		}
		Player player = event.getPlayer();
		if (plugin.isDisabledWorld(player.getWorld().getName())) {
			return;
		}
		if (player.hasPermission("maliks.ac.bypass") || !eligible(player)) {
			plugin.speed().clear(player.getUniqueId());
			return;
		}

		Location from = event.getFrom();
		Location to = event.getTo();
		if (to == null) {
			return;
		}
		double dx = to.getX() - from.getX();
		double dz = to.getZ() - from.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);

		if (!plugin.speed().check(player.getUniqueId(), distance, true)) {
			return;
		}
		plugin.flag(player, CheckType.SPEED,
				String.format(Locale.ROOT, "%.2f blocks/tick > %.2f", distance, speed.maxBlocksPerTick()));
		if (speed.setback()) {
			event.setTo(from.clone().setDirection(to.getDirection()));
		}
	}

	/**
	 * Excludes states where a large horizontal move is legitimate: riding, gliding,
	 * flying, riptiding, swimming, climbing, sneaking, speed or jump potions,
	 * slippery blocks and the ticks right after a teleport.
	 *
	 * <p>
	 * {@code Player#isOnGround()} is deprecated because the client controls it. The
	 * value is only ever used to skip a move: a spoofed value can hide a player
	 * from this check, but it can never cause a false flag.
	 */
	@SuppressWarnings("deprecation")
	private boolean eligible(Player player) {
		if (!player.isOnGround()) {
			return false;
		}
		if (player.isInsideVehicle() || player.isGliding() || player.isFlying() || player.isRiptiding()
				|| player.isSwimming() || player.isClimbing() || player.isSneaking()) {
			return false;
		}
		if (player.isInWater() || player.isInLava()) {
			return false;
		}
		if (player.hasPotionEffect(PotionEffectType.SPEED) || player.hasPotionEffect(PotionEffectType.JUMP_BOOST)) {
			return false;
		}
		Material below = player.getLocation().subtract(0, 0.1, 0).getBlock().getType();
		if (below == Material.ICE || below == Material.PACKED_ICE || below == Material.BLUE_ICE
				|| below == Material.FROSTED_ICE || below == Material.SLIME_BLOCK) {
			return false;
		}
		return !plugin.recentlyTeleported(player.getUniqueId());
	}
}
