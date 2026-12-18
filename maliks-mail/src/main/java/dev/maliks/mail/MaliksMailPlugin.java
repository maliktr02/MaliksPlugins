package dev.maliks.mail;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.Migration;
import dev.maliks.api.Placeholder;
import dev.maliks.mail.command.MailCommand;
import dev.maliks.mail.config.MailSettings;
import dev.maliks.mail.economy.EconomyBridge;
import dev.maliks.mail.economy.VaultEconomyBridge;
import dev.maliks.mail.listener.MailListener;
import dev.maliks.mail.storage.MailRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksMail: offline messaging with money attachments.
 *
 * <p>
 * Messages live in the database, so players receive them whenever they next
 * join. Money mail is withdrawn from the sender immediately through Vault and
 * rides the message row in cents; the recipient's first read flips an atomic
 * claimed flag before the payout, so the same message pays out at most once.
 * Item attachments are deliberately out of scope.
 */
public final class MaliksMailPlugin extends JavaPlugin {

	private MaliksAPI api;
	private volatile MailSettings settings;
	private MailRepository repository;
	private EconomyBridge economy;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksMail cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		api.messages().register(this);
		saveDefaultConfig();
		this.settings = MailSettings.load(getConfig());
		api.storage().applyMigrations("mail", getClassLoader(),
				List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));

		this.repository = new MailRepository(api.storage());
		this.economy = new VaultEconomyBridge();

		getServer().getPluginManager().registerEvents(new MailListener(this), this);
		registerCommands();

		getLogger().info(() -> "MaliksMail " + getPluginMeta().getVersion() + " enabled");
	}

	/** Reloads configuration and messages; stored mail is untouched. */
	public void reload() {
		reloadConfig();
		this.settings = MailSettings.load(getConfig());
		api.messages().reload();
	}

	private void registerCommands() {
		PluginCommand mail = getCommand("mail");
		if (mail != null) {
			mail.setExecutor(new MailCommand(this));
			mail.setTabCompleter(new MailCommand(this));
		} else {
			getLogger().warning("Command 'mail' is not declared in plugin.yml.");
		}
	}

	// ----------------------------------------------------------------- flows

	/** Stores a plain message for a (possibly offline) player. */
	public void send(Player sender, UUID target, String targetName, String body) {
		repository.insert(sender.getUniqueId(), target, body, 0)
				.thenAccept(id -> api.scheduler()
						.runSync(() -> messages().send(sender, "mail.sent", Placeholder.of("player", targetName))))
				.exceptionally(failure -> {
					getLogger().log(Level.WARNING, "Could not store mail", failure);
					api.scheduler().runSync(() -> messages().send(sender, "mail.failed"));
					return null;
				});
	}

	/** Withdraws money first, then stores it on the message row. */
	public void sendMoney(Player sender, UUID target, String targetName, BigDecimal amount) {
		if (!economy.available()) {
			messages().send(sender, "mail.money-unavailable");
			return;
		}
		if (!economy.withdraw(sender.getUniqueId(), amount)) {
			messages().send(sender, "mail.not-enough-money", Placeholder.of("money", format(amount)));
			return;
		}
		long cents = amount.movePointRight(2).longValueExact();
		repository.insert(sender.getUniqueId(), target, "", cents)
				.thenAccept(id -> api.scheduler()
						.runSync(() -> messages().send(sender, "mail.money-sent",
								Placeholder.of("money", format(amount)), Placeholder.of("player", targetName))))
				.exceptionally(failure -> {
					getLogger().log(Level.WARNING, "Could not store money mail; refunding sender", failure);
					economy.deposit(sender.getUniqueId(), amount);
					api.scheduler().runSync(() -> messages().send(sender, "mail.failed"));
					return null;
				});
	}

	/** Notifies a joined player about unread mail; safe from any thread. */
	public void notifyUnread(Player player) {
		if (!settings.notifyOnJoin() || !player.isOnline()) {
			return;
		}
		repository.unreadCount(player.getUniqueId()).thenAccept(unread -> {
			if (unread > 0 && player.isOnline()) {
				api.scheduler()
						.runSync(() -> messages().send(player, "mail.inbox-header", Placeholder.of("unread", unread)));
			}
		}).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Could not count unread mail", failure);
			return null;
		});
	}

	// ------------------------------------------------------------------ misc

	/** Completes a storage future with main-thread delivery and one log line. */
	public <T> void complete(CompletableFuture<T> future, Consumer<T> onSuccess) {
		future.thenAccept(value -> api.scheduler().runSync(() -> onSuccess.accept(value))).exceptionally(failure -> {
			getLogger().log(Level.WARNING, "Mail storage failed", failure);
			return null;
		});
	}

	/** Formats money through Vault when one is registered. */
	public String format(BigDecimal amount) {
		if (amount == null) {
			return "";
		}
		return economy.available() ? economy.format(amount) : amount.toPlainString();
	}

	/** Best known name for a player id; falls back to "Unknown". */
	public String displayName(UUID player) {
		Player online = Bukkit.getPlayer(player);
		if (online != null) {
			return online.getName();
		}
		String cached = Bukkit.getOfflinePlayer(player).getName();
		return cached != null ? cached : "Unknown";
	}

	public MailSettings settings() {
		return settings;
	}

	public MailRepository repository() {
		return repository;
	}

	public EconomyBridge economy() {
		return economy;
	}

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}
}
