package dev.maliks.perms.placeholder;

import dev.maliks.api.perms.PermissionCheck;
import dev.maliks.perms.MaliksPermsPlugin;
import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/**
 * PlaceholderAPI expansion: {@code %maliks_perms_<placeholder>%}.
 *
 * <ul>
 * <li>{@code prefix}, {@code suffix} - effective meta</li>
 * <li>{@code group} - primary group name</li>
 * <li>{@code groups} - comma-separated effective groups</li>
 * <li>{@code weight} - weight of the primary group</li>
 * <li>{@code has_<node>} - {@code true} or {@code false}</li>
 * </ul>
 */
public final class PermsPlaceholderExpansion extends PlaceholderExpansion {

	private final MaliksPermsPlugin plugin;

	public PermsPlaceholderExpansion(MaliksPermsPlugin plugin) {
		this.plugin = plugin;
	}

	@Override
	public @NotNull String getIdentifier() {
		return "maliks_perms";
	}

	@Override
	public @NotNull String getAuthor() {
		return "maliks";
	}

	@Override
	public @NotNull String getVersion() {
		return plugin.getPluginMeta().getVersion();
	}

	@Override
	public boolean persist() {
		return true;
	}

	@Override
	public String onRequest(OfflinePlayer player, @NotNull String params) {
		if (player == null) {
			return "";
		}
		String key = params.toLowerCase(Locale.ROOT);
		if (key.startsWith("has_")) {
			String node = params.substring(4);
			return String.valueOf(
					plugin.engine().check(player.getUniqueId(), node, plugin.context()) == PermissionCheck.TRUE);
		}
		return switch (key) {
			case "prefix" -> colorize(plugin.engine().prefix(player.getUniqueId(), plugin.context()).orElse(""));
			case "suffix" -> colorize(plugin.engine().suffix(player.getUniqueId(), plugin.context()).orElse(""));
			case "group", "primary_group" -> plugin.engine().primaryGroup(player.getUniqueId());
			case "groups" -> String.join(",", plugin.engine().groups(player.getUniqueId()));
			case "weight" -> String.valueOf(plugin.engine().group(plugin.engine().primaryGroup(player.getUniqueId()))
					.map(group -> group.weight()).orElse(0));
			default -> null;
		};
	}

	private static String colorize(String text) {
		return text == null ? "" : text.replace('&', '\u00a7');
	}
}
