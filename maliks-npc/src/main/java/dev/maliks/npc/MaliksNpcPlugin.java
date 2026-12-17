package dev.maliks.npc;

import dev.maliks.api.MaliksAPI;
import dev.maliks.api.MaliksMessages;
import dev.maliks.api.MaliksScheduler.MaliksTask;
import dev.maliks.api.Migration;
import dev.maliks.api.audit.AuditService;
import dev.maliks.npc.config.NpcSettings;
import dev.maliks.npc.storage.NpcRepository;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * MaliksNpc: static NPCs on the public API only.
 *
 * <p>
 * Each NPC is an armour stand wearing a player head, so no fake players or
 * packets are involved — MaliksAC keeps working without spoofed-player false
 * positives and the 1.21 → 26.x compatibility promise stays intact. Clicks can
 * run a player command, a console command or a MiniMessage reply; menu entry
 * points (shop, rewards, kits) are plain commands, so this module never depends
 * on another module.
 */
public final class MaliksNpcPlugin extends JavaPlugin {

	private MaliksAPI api;
	private AuditService audit;
	private NpcSettings settings;
	private NpcRepository repository;
	private NpcManager npcs;
	private MaliksTask guardTask;

	@Override
	public void onEnable() {
		this.api = getServer().getServicesManager().load(MaliksAPI.class);
		if (api == null) {
			getLogger().severe("MaliksCore not found. MaliksNpc cannot run without MaliksCore.");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		this.audit = AuditService.findOrNoop(api.services());

		saveDefaultConfig();
		this.settings = NpcSettings.load(getConfig());
		api.messages().register(this);

		try {
			api.storage().applyMigrations("npc", getClassLoader(),
					List.of(new Migration(1, "db/" + api.storage().dialect() + "/V1__init.sql")));
		} catch (RuntimeException exception) {
			getLogger().log(Level.SEVERE, "Could not prepare the npc schema", exception);
			getServer().getPluginManager().disablePlugin(this);
			return;
		}

		this.repository = new NpcRepository(api.storage());
		this.npcs = new NpcManager(this, repository);
		this.npcs.load();

		getServer().getPluginManager().registerEvents(new NpcListener(this), this);
		registerCommands();

		// Re-summon stands lost to world reloads or aggressive cleanup plugins.
		this.guardTask = api.scheduler().runSyncTimer(npcs::respawnMissing, 20L * 60, 20L * 60 * 30);

		getLogger().info(() -> "MaliksNpc " + getPluginMeta().getVersion() + " enabled");
	}

	@Override
	public void onDisable() {
		if (guardTask != null) {
			guardTask.cancel();
		}
		if (npcs != null) {
			npcs.despawnAll();
		}
	}

	/**
	 * Reloads configuration, respawns every stand with the new look and reloads
	 * messages.
	 */
	public void reload() {
		reloadConfig();
		this.settings = NpcSettings.load(getConfig());
		api.messages().reload();
		if (npcs.loaded()) {
			npcs.despawnAll();
			npcs.load();
		}
	}

	// ------------------------------------------------------------------ access

	public MaliksAPI api() {
		return api;
	}

	public MaliksMessages messages() {
		return api.messages();
	}

	public AuditService audit() {
		return audit;
	}

	public NpcSettings settings() {
		return settings;
	}

	public NpcRepository repository() {
		return repository;
	}

	public NpcManager npcs() {
		return npcs;
	}

	// ------------------------------------------------------------------ wiring

	private void registerCommands() {
		PluginCommand npc = getCommand("npc");
		if (npc != null) {
			NpcCommand executor = new NpcCommand(this);
			npc.setExecutor(executor);
			npc.setTabCompleter(executor);
		} else {
			getLogger().warning("Command 'npc' is not declared in plugin.yml.");
		}
	}
}
