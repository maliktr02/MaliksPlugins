package dev.maliks.ac.listener;

import dev.maliks.ac.MaliksAcPlugin;
import dev.maliks.ac.api.CheckType;
import dev.maliks.ac.check.ReachCheck;
import dev.maliks.ac.config.AcSettings;
import java.util.Locale;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.BoundingBox;

/**
 * Melee checks: reach, clicks per second and multi-target attacks.
 *
 * <p>
 * Only direct player attacks are inspected. Projectiles, explosions and pet
 * damage are ignored, because none of the three checks can judge them.
 */
public final class CombatListener implements Listener {

	private final MaliksAcPlugin plugin;

	public CombatListener(MaliksAcPlugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onAttack(EntityDamageByEntityEvent event) {
		AcSettings settings = plugin.settings();
		if (!settings.enabled()) {
			return;
		}
		if (!(event.getDamager() instanceof Player player)) {
			return;
		}
		Entity target = event.getEntity();
		if (plugin.isDisabledWorld(player.getWorld().getName())) {
			return;
		}
		if (player.hasPermission("maliks.ac.bypass")) {
			return;
		}

		long now = System.currentTimeMillis();
		boolean cancel = false;

		AcSettings.ReachSettings reach = settings.reach();
		if (reach.enabled()) {
			double distance = ReachCheck.distance(player.getEyeLocation().getX(), player.getEyeLocation().getY(),
					player.getEyeLocation().getZ(), boxOf(target));
			double allowed = reach.maxReach()
					+ ReachCheck.pingTolerance(player.getPing(), reach.pingTolerancePerMs(), reach.maxPingTolerance());
			if (distance > allowed) {
				plugin.flag(player, CheckType.REACH,
						String.format(Locale.ROOT, "distance %.2f > %.2f", distance, allowed));
				cancel |= reach.cancel();
			}
		}

		AcSettings.AttackRateSettings attackRate = settings.attackRate();
		if (attackRate.enabled()) {
			int clicks = plugin.clicks().record(player.getUniqueId(), now, attackRate.windowMs());
			if (clicks > attackRate.maxCps()) {
				plugin.flag(player, CheckType.ATTACK_RATE, clicks + " clicks/" + attackRate.windowMs() + "ms");
				cancel |= attackRate.cancel();
			}
		}

		AcSettings.KillauraSettings killaura = settings.killaura();
		if (killaura.enabled()) {
			int targets = plugin.aura().record(player.getUniqueId(), target.getEntityId(), now, killaura.windowMs());
			if (targets > killaura.maxTargets()) {
				plugin.flag(player, CheckType.KILLAURA, targets + " targets/" + killaura.windowMs() + "ms");
				cancel |= killaura.cancel();
			}
		}

		if (cancel) {
			event.setCancelled(true);
		}
	}

	private static BoundingBox boxOf(Entity entity) {
		return entity.getBoundingBox();
	}
}
