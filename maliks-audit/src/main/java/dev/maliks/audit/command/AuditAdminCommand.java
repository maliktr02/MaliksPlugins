package dev.maliks.audit.command;

import dev.maliks.api.Placeholder;
import dev.maliks.audit.MaliksAuditPlugin;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/** {@code /auditadmin <reload|purge [days]>}. */
public final class AuditAdminCommand implements CommandExecutor, TabCompleter {

	private final MaliksAuditPlugin plugin;

	public AuditAdminCommand(MaliksAuditPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
		if (args.length == 0) {
			plugin.messages().send(sender, "audit.admin-usage");
			return true;
		}
		return switch (args[0].toLowerCase(Locale.ROOT)) {
			case "reload" -> reload(sender);
			case "purge" -> purge(sender, args);
			default -> {
				plugin.messages().send(sender, "audit.admin-usage");
				yield true;
			}
		};
	}

	private boolean reload(CommandSender sender) {
		plugin.reload();
		plugin.messages().send(sender, "audit.admin.reloaded");
		return true;
	}

	private boolean purge(CommandSender sender, String[] args) {
		int days = plugin.settings().retentionDays();
		if (args.length > 1) {
			try {
				days = Integer.parseInt(args[1]);
			} catch (NumberFormatException exception) {
				days = -1;
			}
		}
		if (days < 1) {
			plugin.messages().send(sender, "audit.admin-usage");
			return true;
		}
		long cutoff = System.currentTimeMillis() - days * 86_400_000L;
		int horizon = days;
		CompletableFuture<List<Integer>> counts = plugin.repository().purgeEvents(cutoff)
				.thenCombine(plugin.repository().purgeBlocks(cutoff), List::of);
		plugin.complete(counts, sender, "audit.failed",
				rows -> plugin.messages().send(sender, "audit.admin.purged", Placeholder.of("events", rows.get(0)),
						Placeholder.of("blocks", rows.get(1)), Placeholder.of("days", horizon)));
		return true;
	}

	@Override
	public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
		if (args.length == 1) {
			return List.of("reload", "purge").stream()
					.filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
		}
		if (args.length == 2 && args[0].equalsIgnoreCase("purge")) {
			return List.of("7", "30", "90").stream().filter(option -> option.startsWith(args[1])).toList();
		}
		return List.of();
	}
}
