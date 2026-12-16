package dev.maliks.teleport.config;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

/** Type-safe view over {@code config.yml}. */
public record TeleportSettings(Homes homes, Warps warps, Tuning teleport, Tpa tpa, Spawn spawn, Rtp rtp) {

	public record Homes(int defaultLimit, int permissionCeiling, String defaultName, int maxNameLength) {
	}

	public record Warps(int maxNameLength, boolean filterByPermission) {
	}

	public record Tuning(int warmupSeconds, int cooldownSeconds, boolean cancelOnMove, boolean cancelOnDamage,
			double moveTolerance) {
	}

	public record Tpa(boolean enabled, int requestTimeoutSeconds, int maxOutgoing) {
	}

	public record Spawn(boolean enabled) {
	}

	public record Rtp(boolean enabled, double centerX, double centerZ, double minRadius, double maxRadius, int attempts,
			Set<String> disabledWorlds, Set<Material> unsafeBlocks) {

		public Rtp {
			disabledWorlds = Collections.unmodifiableSet(new LinkedHashSet<>(disabledWorlds));
			unsafeBlocks = Collections.unmodifiableSet(new LinkedHashSet<>(unsafeBlocks));
		}

		public boolean isWorldDisabled(String worldName) {
			return worldName != null && disabledWorlds.contains(worldName.toLowerCase(Locale.ROOT));
		}
	}

	public static TeleportSettings load(FileConfiguration config) {
		int defaultLimit = Math.max(0, config.getInt("homes.default-limit", 3));
		int ceiling = Math.max(defaultLimit, config.getInt("homes.permission-ceiling", 100));
		String defaultName = normalizeName(config.getString("homes.default-name", "home"), "home");
		int maxHomeName = Math.max(1, Math.min(32, config.getInt("homes.max-name-length", 16)));
		Homes homes = new Homes(defaultLimit, ceiling, defaultName, maxHomeName);

		Warps warps = new Warps(Math.max(1, Math.min(64, config.getInt("warps.max-name-length", 32))),
				config.getBoolean("warps.filter-by-permission", true));

		Tuning teleport = new Tuning(Math.max(0, config.getInt("teleport.warmup-seconds", 3)),
				Math.max(0, config.getInt("teleport.cooldown-seconds", 5)),
				config.getBoolean("teleport.cancel-on-move", true),
				config.getBoolean("teleport.cancel-on-damage", true),
				Math.max(0.0, config.getDouble("teleport.move-tolerance", 0.5)));

		Tpa tpa = new Tpa(config.getBoolean("tpa.enabled", true),
				Math.max(5, config.getInt("tpa.request-timeout-seconds", 60)),
				Math.max(1, Math.min(100, config.getInt("tpa.max-outgoing", 3))));

		Spawn spawn = new Spawn(config.getBoolean("spawn.enabled", true));

		double minRadius = Math.max(0.0, config.getDouble("rtp.min-radius", 100.0));
		double maxRadius = Math.max(minRadius + 1.0, config.getDouble("rtp.max-radius", 5000.0));
		Rtp rtp = new Rtp(config.getBoolean("rtp.enabled", true), config.getDouble("rtp.center-x", 0.0),
				config.getDouble("rtp.center-z", 0.0), minRadius, maxRadius,
				Math.max(1, Math.min(512, config.getInt("rtp.attempts", 32))),
				lowerCaseSet(config.getStringList("rtp.disabled-worlds")), parseUnsafeBlocks(config));

		return new TeleportSettings(homes, warps, teleport, tpa, spawn, rtp);
	}

	public static boolean isValidName(String name, int maxLength) {
		if (name == null || name.isEmpty() || name.length() > maxLength) {
			return false;
		}
		for (int index = 0; index < name.length(); index++) {
			char character = name.charAt(index);
			boolean allowed = (character >= 'a' && character <= 'z') || (character >= '0' && character <= '9')
					|| character == '_' || character == '-';
			if (!allowed) {
				return false;
			}
		}
		return true;
	}

	private static String normalizeName(String raw, String fallback) {
		if (raw == null) {
			return fallback;
		}
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		return normalized.isEmpty() ? fallback : normalized;
	}

	private static Set<String> lowerCaseSet(List<String> values) {
		Set<String> result = new LinkedHashSet<>();
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				result.add(value.trim().toLowerCase(Locale.ROOT));
			}
		}
		return result;
	}

	private static Set<Material> parseUnsafeBlocks(FileConfiguration config) {
		if (!config.contains("rtp.unsafe-blocks")) {
			return defaultUnsafeBlocks();
		}
		Set<Material> materials = new LinkedHashSet<>();
		for (String raw : config.getStringList("rtp.unsafe-blocks")) {
			Material material = Material.matchMaterial(raw == null ? "" : raw.trim());
			if (material != null) {
				materials.add(material);
			}
		}
		return materials;
	}

	public static Set<Material> defaultUnsafeBlocks() {
		Set<Material> materials = new LinkedHashSet<>();
		materials.add(Material.LAVA);
		materials.add(Material.WATER);
		materials.add(Material.FIRE);
		materials.add(Material.SOUL_FIRE);
		materials.add(Material.CAMPFIRE);
		materials.add(Material.SOUL_CAMPFIRE);
		materials.add(Material.MAGMA_BLOCK);
		materials.add(Material.CACTUS);
		materials.add(Material.SWEET_BERRY_BUSH);
		materials.add(Material.POWDER_SNOW);
		materials.add(Material.WITHER_ROSE);
		materials.add(Material.NETHER_PORTAL);
		return materials;
	}
}
