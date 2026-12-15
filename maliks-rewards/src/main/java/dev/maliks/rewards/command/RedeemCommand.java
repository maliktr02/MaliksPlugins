package dev.maliks.rewards.command;

import dev.maliks.api.Placeholder;
import dev.maliks.rewards.MaliksRewardsPlugin;
import dev.maliks.rewards.api.CodeResult;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /redeem <code>} command. */
public final class RedeemCommand implements CommandExecutor {

	private final MaliksRewardsPlugin plugin;

	public RedeemCommand(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
			String @NotNull [] args) {
		if (!(sender instanceof Player player)) {
			plugin.messages().send(sender, "general.player-only");
			return true;
		}
		if (!player.hasPermission("maliks.rewards.redeem")) {
			plugin.messages().send(player, "general.no-permission");
			return true;
		}
		if (args.length != 1) {
			plugin.messages().send(player, "general.usage", Placeholder.of("usage", "/redeem <code>"));
			return true;
		}
		plugin.rewardsService().redeemCode(player.getUniqueId(), args[0])
				.thenAccept(result -> plugin.scheduler().runSync(() -> announce(player, result, args[0])));
		return true;
	}

	private void announce(Player player, CodeResult result, String rawCode) {
		String code = result.code() == null || result.code().isBlank() ? rawCode : result.code();
		Placeholder placeholder = Placeholder.of("code", code);
		switch (result.status()) {
			case REDEEMED -> plugin.messages().send(player, "rewards.code.redeemed", placeholder);
			case UNKNOWN -> plugin.messages().send(player, "rewards.code.unknown", placeholder);
			case ALREADY_REDEEMED -> plugin.messages().send(player, "rewards.code.already", placeholder);
			case EXHAUSTED -> plugin.messages().send(player, "rewards.code.exhausted", placeholder);
			case EXPIRED -> plugin.messages().send(player, "rewards.code.expired", placeholder);
			case NO_PERMISSION -> plugin.messages().send(player, "general.no-permission");
		}
	}
}
