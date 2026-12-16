package dev.maliks.teleport.command;

import dev.maliks.api.Placeholder;
import dev.maliks.teleport.MaliksTeleportPlugin;
import dev.maliks.teleport.config.TeleportSettings;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /rtp} command. */
public final class RtpCommand implements CommandExecutor {

	private final MaliksTeleportPlugin plugin;

	public RtpCommand(MaliksTeleportPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.teleport.rtp")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length != 0) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/rtp"));
			return true;
		}
		TeleportSettings.Rtp rtp = plugin.settings().rtp();
		World world = player.getWorld();
		if (!rtp.enabled() || rtp.isWorldDisabled(world.getName())) {
			plugin.messages().send(player, "teleport.rtp.disabled");
			return true;
		}
		Location location = findSafeLocation(world, rtp);
		if (location == null) {
			plugin.messages().send(player, "teleport.rtp.failed");
			return true;
		}
		plugin.teleport(player, location, "teleport.rtp.teleported");
		return true;
	}

	private static Location findSafeLocation(World world, TeleportSettings.Rtp rtp) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		WorldBorder border = world.getWorldBorder();
		double minSquared = rtp.minRadius() * rtp.minRadius();
		double maxSquared = rtp.maxRadius() * rtp.maxRadius();
		for (int attempt = 0; attempt < rtp.attempts(); attempt++) {
			double distance = Math.sqrt(random.nextDouble(minSquared, maxSquared));
			double angle = random.nextDouble(0.0, Math.PI * 2.0);
			double x = rtp.centerX() + Math.cos(angle) * distance;
			double z = rtp.centerZ() + Math.sin(angle) * distance;
			int blockX = (int) Math.floor(x);
			int blockZ = (int) Math.floor(z);
			Location candidate = new Location(world, blockX + 0.5, 0.0, blockZ + 0.5);
			if (!border.isInside(candidate)) {
				continue;
			}
			Block ground = world.getHighestBlockAt(blockX, blockZ);
			while (ground.getY() > world.getMinHeight() && !ground.getType().isSolid()) {
				if (ground.isLiquid() || rtp.unsafeBlocks().contains(ground.getType())) {
					break;
				}
				ground = ground.getRelative(BlockFace.DOWN);
			}
			if (ground.isLiquid() || !ground.getType().isSolid() || rtp.unsafeBlocks().contains(ground.getType())) {
				continue;
			}
			int y = ground.getY() + 1;
			if (y <= world.getMinHeight() || y >= world.getMaxHeight() - 1) {
				continue;
			}
			Block feet = world.getBlockAt(blockX, y, blockZ);
			Block head = world.getBlockAt(blockX, y + 1, blockZ);
			if (!feet.isPassable() || !head.isPassable()) {
				continue;
			}
			candidate.setY(y);
			candidate.setYaw(random.nextFloat() * 360.0F - 180.0F);
			candidate.setPitch(0.0F);
			return candidate;
		}
		return null;
	}
}
