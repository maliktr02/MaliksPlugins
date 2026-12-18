package dev.maliks.jobs.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.jobs.MaliksJobsPlugin;
import dev.maliks.jobs.config.JobsSettings.Job;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Builds the jobs chest menus.
 *
 * <p>
 * Menus are viewer-specific and rebuilt on open: progress lines always show the
 * freshest in-memory XP, and the select button appears or disappears with the
 * viewer's current job.
 */
public final class JobsMenus {

	private static final int BROWSE_SIZE = 54;
	private static final int ITEM_SLOTS = 45;
	private static final int BACK_SLOT = 49;

	private final MaliksJobsPlugin plugin;

	public JobsMenus(MaliksJobsPlugin plugin) {
		this.plugin = plugin;
	}

	/** Job overview; one icon per configured job. */
	public Menu browse(Player viewer) {
		Menu.Builder builder = Menu.builder(plugin.messages().get(viewer, "jobs.browse-title")).size(BROWSE_SIZE)
				.fill(filler());
		int slot = 0;
		for (Job job : plugin.settings().jobs().values()) {
			if (slot >= ITEM_SLOTS) {
				break;
			}
			Job captured = job;
			builder.item(slot++,
					MenuItem.of(icon(material(job), plugin.messages().parse(job.display()), browseLore(job, viewer)),
							click -> click.open(info(captured, viewer))));
		}
		return builder.build();
	}

	/** Detail menu for one job with the join button. */
	public Menu info(Job job, Player viewer) {
		Menu.Builder builder = Menu
				.builder(plugin.messages().get(viewer, "jobs.info-title", Placeholder.of("job", plain(job.display()))))
				.size(BROWSE_SIZE).fill(filler());
		List<Component> lore = new ArrayList<>(infoLore(job, viewer));
		builder.item(22, MenuItem.display(icon(material(job), plugin.messages().parse(job.display()), lore)));

		boolean current = job.id().equals(plugin.engine().jobOf(viewer.getUniqueId()));
		if (current) {
			builder.item(30, MenuItem
					.display(icon(Material.MAP, plugin.messages().get(viewer, "jobs.selected-button"), List.of())));
		} else {
			builder.item(30, MenuItem.of(
					icon(Material.LIME_DYE, plugin.messages().get(viewer, "jobs.select-button"), List.of()), click -> {
						click.close();
						plugin.selectJob(viewer, job);
					}));
		}
		builder.item(BACK_SLOT, MenuItem.of(icon(Material.ARROW, plugin.messages().parse("<yellow>Back"), List.of()),
				click -> click.back()));
		return builder.build();
	}

	private List<Component> browseLore(Job job, Player viewer) {
		List<Component> lore = new ArrayList<>();
		lore.add(progressLine(job, viewer));
		if (isLocked(job, viewer)) {
			lore.add(plugin.messages().get(viewer, "jobs.locked", Placeholder.of("job", plain(job.display()))));
		}
		return lore;
	}

	private List<Component> infoLore(Job job, Player viewer) {
		List<Component> lore = new ArrayList<>();
		lore.add(progressLine(job, viewer));
		if (isLocked(job, viewer)) {
			lore.add(plugin.messages().get(viewer, "jobs.locked", Placeholder.of("job", plain(job.display()))));
		}
		return lore;
	}

	private Component progressLine(Job job, Player viewer) {
		long[] progress = plugin.engine().progressOf(viewer.getUniqueId(), job.id());
		int level = (int) progress[0];
		long xp = progress[1];
		if (job.atMax(level)) {
			return plugin.messages().get(viewer, "jobs.progress-max", Placeholder.of("level", level),
					Placeholder.of("xp", xp));
		}
		return plugin.messages().get(viewer, "jobs.progress", Placeholder.of("level", level), Placeholder.of("xp", xp),
				Placeholder.of("needed", job.xpToNext(level)));
	}

	private boolean isLocked(Job job, Player viewer) {
		return !job.permission().isBlank() && !viewer.hasPermission(job.permission());
	}

	private static Material material(Job job) {
		Material material = Material.matchMaterial(job.icon());
		return material == null ? Material.BOOK : material;
	}

	private MenuItem filler() {
		return MenuItem.display(new ItemStack(Material.GRAY_STAINED_GLASS_PANE));
	}

	private static ItemStack icon(Material material, Component name, List<Component> lore) {
		ItemStack stack = new ItemStack(material);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(name);
			meta.lore(lore);
			stack.setItemMeta(meta);
		}
		return stack;
	}

	/**
	 * Strips MiniMessage tags so display names can be used as plain placeholders.
	 */
	private static String plain(String miniMessage) {
		return miniMessage.replaceAll("<[^>]+>", "").trim();
	}
}
