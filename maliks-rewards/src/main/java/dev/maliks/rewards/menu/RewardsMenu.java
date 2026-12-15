package dev.maliks.rewards.menu;

import dev.maliks.api.Placeholder;
import dev.maliks.api.menu.Menu;
import dev.maliks.api.menu.MenuItem;
import dev.maliks.rewards.MaliksRewardsPlugin;
import dev.maliks.rewards.api.DailyStatus;
import dev.maliks.rewards.api.QuestStatus;
import dev.maliks.rewards.conditional.ConditionalStatus;
import dev.maliks.rewards.quest.QuestService;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Builds and opens the {@code /rewards} chest menu. */
public final class RewardsMenu {

	private static final int[] SLOTS_27 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};
	private static final int[] SLOTS_54 = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32,
			33, 34, 37, 38, 39, 40, 41, 42, 43};

	private final MaliksRewardsPlugin plugin;

	public RewardsMenu(MaliksRewardsPlugin plugin) {
		this.plugin = plugin;
	}

	public void open(MaliksRewardsPlugin plugin, Player player) {
		CompletableFuture<DailyStatus> daily = plugin.rewardsService().dailyStatus(player.getUniqueId());
		CompletableFuture<List<QuestStatus>> quests = plugin.rewardsService().quests(player.getUniqueId());
		CompletableFuture<List<ConditionalStatus>> conditional = plugin.conditionalService()
				.statuses(player.getUniqueId());
		CompletableFuture.allOf(daily, quests, conditional).whenComplete((ignored, failure) -> {
			if (failure != null) {
				plugin.getLogger().warning("Could not build the rewards menu: " + failure.getMessage());
				return;
			}
			plugin.scheduler().runSync(() -> {
				if (player.isOnline()) {
					render(player, daily.join(), quests.join(), conditional.join());
				}
			});
		});
	}

	private void render(Player player, DailyStatus daily, List<QuestStatus> quests,
			List<ConditionalStatus> conditional) {
		int itemCount = 1 + quests.size() + conditional.size();
		int size = itemCount <= 14 ? 27 : 54;
		int[] slots = size == 27 ? SLOTS_27 : SLOTS_54;

		Menu.Builder builder = plugin.menuService().builder(plugin.messages().get(player, "rewards.menu.title"))
				.size(size)
				.fill(MenuItem.display(icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of())));

		builder.item(4, dailyItem(player, daily));
		int index = 0;
		for (QuestStatus quest : quests) {
			if (index >= slots.length) {
				break;
			}
			builder.item(slots[index++], questItem(player, quest));
		}
		for (ConditionalStatus status : conditional) {
			if (index >= slots.length) {
				break;
			}
			builder.item(slots[index++], conditionalItem(player, status));
		}
		plugin.menuService().open(player, builder.build());
	}

	private MenuItem dailyItem(Player player, DailyStatus status) {
		List<Component> lore = new ArrayList<>();
		String statusKey;
		if (status.claimedToday()) {
			statusKey = "rewards.menu.lore-claimed";
		} else if (plugin.settings().daily().enabled()) {
			statusKey = "rewards.menu.lore-ready";
		} else {
			statusKey = "rewards.menu.lore-locked";
		}
		lore.add(plugin.messages().get(player, statusKey));
		lore.add(plugin.messages().get(player, "rewards.menu.lore-streak", Placeholder.of("streak", status.streak())));
		ItemStack icon = icon(Material.CLOCK, plugin.messages().get(player, "rewards.menu.daily-name"), lore);
		return MenuItem.of(icon, click -> plugin.rewardsService().claimDaily(player.getUniqueId())
				.thenAccept(result -> plugin.scheduler().runSync(() -> {
					plugin.announceDaily(player, result, true);
					open(plugin, player);
				})));
	}

	private MenuItem questItem(Player player, QuestStatus status) {
		boolean ready = status.canClaim() && canUseQuest(player, status.id());
		List<Component> lore = new ArrayList<>();
		lore.add(plugin.messages().get(player, "rewards.menu.lore-progress",
				Placeholder.of("progress", status.progress()), Placeholder.of("target", status.target())));
		if (status.claimed()) {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-claimed"));
		} else if (ready) {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-ready"));
		} else {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-locked"));
		}
		ItemStack icon = icon(questMaterial(status.objective()),
				plugin.messages().get(player, "rewards.menu.quest-name", Placeholder.of("quest", status.id())), lore);
		return MenuItem.of(icon, click -> plugin.rewardsService().claimQuest(player.getUniqueId(), status.id())
				.thenAccept(result -> plugin.scheduler().runSync(() -> {
					plugin.announceQuest(player, result);
					open(plugin, player);
				})));
	}

	private MenuItem conditionalItem(Player player, ConditionalStatus status) {
		List<Component> lore = new ArrayList<>();
		if (status.claimed()) {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-claimed"));
		} else if (status.canClaim()) {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-ready"));
		} else {
			lore.add(plugin.messages().get(player, "rewards.menu.lore-locked"));
		}
		ItemStack icon = icon(Material.NETHER_STAR,
				plugin.messages().get(player, "rewards.menu.reward-name", Placeholder.of("reward", status.rewardId())),
				lore);
		return MenuItem.of(icon, click -> plugin.conditionalService().claim(player.getUniqueId(), status.rewardId())
				.thenAccept(result -> plugin.scheduler().runSync(() -> {
					plugin.announceConditional(player, result);
					open(plugin, player);
				})));
	}

	private boolean canUseQuest(Player player, String questId) {
		var definition = plugin.questService().definition(questId);
		return definition != null && plugin.permissions().has(player.getUniqueId(), definition.permission());
	}

	private static Material questMaterial(String objective) {
		if (objective == null) {
			return Material.PAPER;
		}
		if (objective.startsWith("break.")) {
			return Material.IRON_PICKAXE;
		}
		if (objective.startsWith("kill.")) {
			return Material.IRON_SWORD;
		}
		if (objective.startsWith("craft.")) {
			return Material.CRAFTING_TABLE;
		}
		if (objective.equalsIgnoreCase("vote")) {
			return Material.PAPER;
		}
		return Material.BOOK;
	}

	private static ItemStack icon(Material material, Component name, List<Component> lore) {
		ItemStack stack = new ItemStack(material);
		ItemMeta meta = stack.getItemMeta();
		if (meta != null) {
			meta.displayName(name);
			if (lore != null && !lore.isEmpty()) {
				meta.lore(lore);
			}
			stack.setItemMeta(meta);
		}
		return stack;
	}
}
