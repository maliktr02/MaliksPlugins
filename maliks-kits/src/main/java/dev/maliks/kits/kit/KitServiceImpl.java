package dev.maliks.kits.kit;

import dev.maliks.api.claim.ClaimService;
import dev.maliks.kits.api.KitClaimResult;
import dev.maliks.kits.api.KitClaimStatus;
import dev.maliks.kits.api.KitService;
import dev.maliks.kits.api.KitStatus;
import dev.maliks.kits.config.KitDefinition;
import dev.maliks.kits.config.KitSettings;
import dev.maliks.kits.grant.KitGiver;
import dev.maliks.kits.storage.KitRepository;
import dev.maliks.kits.util.PermissionTester;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Default {@link KitService}: one-time kits use Core's claim ledger, repeating
 * kits use the cooldown table.
 */
public final class KitServiceImpl implements KitService {

	/** Permission required to claim any kit. */
	public static final String USE_PERMISSION = "maliks.kits.use";
	/** Permission that skips every cooldown. */
	public static final String BYPASS_PERMISSION = "maliks.kits.cooldown.bypass";
	/** Prefix of cooldown tier permissions. */
	public static final String TIER_PERMISSION_PREFIX = "maliks.kits.cooldown.";
	private static final String ONE_TIME_PERIOD = "once";

	private final KitSettings settings;
	private final ClaimService claims;
	private final KitRepository repository;
	private final PermissionTester permissions;
	private final KitGiver giver;
	private final Clock clock;

	public KitServiceImpl(KitSettings settings, ClaimService claims, KitRepository repository,
			PermissionTester permissions, KitGiver giver, Clock clock) {
		this.settings = settings;
		this.claims = claims;
		this.repository = repository;
		this.permissions = permissions;
		this.giver = giver;
		this.clock = clock;
	}

	@Override
	public Set<String> kitIds() {
		return settings.kits().keySet();
	}

	@Override
	public boolean exists(String kitId) {
		return settings.kit(kitId) != null;
	}

	@Override
	public CompletableFuture<KitStatus> status(UUID player, String kitId) {
		KitDefinition kit = settings.kit(kitId);
		if (kit == null) {
			return CompletableFuture.completedFuture(new KitStatus(normalize(kitId), false, false, 0L));
		}
		if (kit.oneTime()) {
			return claims.isClaimed(player, rewardKey(kit), ONE_TIME_PERIOD)
					.thenApply(claimed -> new KitStatus(kit.id(), true, claimed, 0L));
		}
		long cooldownMillis = effectiveCooldownMillis(player, kit);
		long now = clock.millis();
		return repository.lastUsed(player, kit.id())
				.thenApply(last -> new KitStatus(kit.id(), false, false, remaining(last, now, cooldownMillis)));
	}

	@Override
	public CompletableFuture<Map<String, KitStatus>> statuses(UUID player) {
		long now = clock.millis();
		CompletableFuture<Map<String, Long>> usage = repository.usage(player);
		Map<String, CompletableFuture<KitStatus>> pending = new LinkedHashMap<>();
		for (KitDefinition kit : settings.kits().values()) {
			if (kit.oneTime()) {
				pending.put(kit.id(), claims.isClaimed(player, rewardKey(kit), ONE_TIME_PERIOD)
						.thenApply(claimed -> new KitStatus(kit.id(), true, claimed, 0L)));
			}
		}
		return usage.thenCompose(used -> {
			for (KitDefinition kit : settings.kits().values()) {
				if (kit.oneTime()) {
					continue;
				}
				long cooldownMillis = effectiveCooldownMillis(player, kit);
				long last = used.getOrDefault(kit.id(), -1L);
				pending.put(kit.id(), CompletableFuture
						.completedFuture(new KitStatus(kit.id(), false, false, remaining(last, now, cooldownMillis))));
			}
			List<CompletableFuture<Void>> all = new ArrayList<>();
			for (CompletableFuture<KitStatus> future : pending.values()) {
				all.add(future.thenApply(ignored -> null));
			}
			return CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).thenApply(ignored -> {
				Map<String, KitStatus> result = new LinkedHashMap<>();
				for (KitDefinition kit : settings.kits().values()) {
					result.put(kit.id(), pending.get(kit.id()).join());
				}
				return result;
			});
		});
	}

	@Override
	public CompletableFuture<KitClaimResult> claim(UUID player, String kitId) {
		String normalized = normalize(kitId);
		KitDefinition kit = settings.kits().get(normalized);
		if (kit == null) {
			return CompletableFuture.completedFuture(new KitClaimResult(KitClaimStatus.UNKNOWN, normalized, 0L, 0L));
		}
		if (!has(player, USE_PERMISSION) || (!kit.permission().isBlank() && !has(player, kit.permission()))) {
			return CompletableFuture
					.completedFuture(new KitClaimResult(KitClaimStatus.NO_PERMISSION, kit.id(), 0L, 0L));
		}
		if (kit.oneTime()) {
			return claims.claim(player, rewardKey(kit), ONE_TIME_PERIOD).thenApply(result -> {
				if (result.claimed()) {
					giver.give(player, kit);
					return new KitClaimResult(KitClaimStatus.CLAIMED, kit.id(), 0L, 0L);
				}
				return new KitClaimResult(KitClaimStatus.ALREADY_CLAIMED, kit.id(), 0L, 0L);
			});
		}
		long cooldownMillis = effectiveCooldownMillis(player, kit);
		long now = clock.millis();
		return repository.tryUse(player, kit.id(), now, cooldownMillis).thenCompose(used -> {
			if (used) {
				giver.give(player, kit);
				return CompletableFuture
						.completedFuture(new KitClaimResult(KitClaimStatus.CLAIMED, kit.id(), 0L, cooldownMillis));
			}
			return repository.lastUsed(player, kit.id())
					.thenApply(last -> new KitClaimResult(KitClaimStatus.ON_COOLDOWN, kit.id(),
							remaining(last, now, cooldownMillis), cooldownMillis));
		});
	}

	@Override
	public CompletableFuture<Void> reset(UUID player, String kitId) {
		KitDefinition kit = settings.kit(kitId);
		if (kit == null) {
			return CompletableFuture.completedFuture(null);
		}
		return repository.clear(player, kit.id()).thenCompose(ignored -> {
			if (!kit.oneTime()) {
				return CompletableFuture.completedFuture(null);
			}
			return claims.revokeAll(player, rewardKey(kit)).thenApply(revoked -> null);
		});
	}

	@Override
	public CompletableFuture<Void> resetAll(UUID player) {
		List<CompletableFuture<?>> futures = new ArrayList<>();
		futures.add(repository.clearAll(player));
		for (KitDefinition kit : settings.kits().values()) {
			if (kit.oneTime()) {
				futures.add(claims.revokeAll(player, rewardKey(kit)));
			}
		}
		return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
	}

	/** Effective cooldown in milliseconds after permission-tier multipliers. */
	public long effectiveCooldownMillis(UUID player, KitDefinition kit) {
		if (kit.oneTime() || kit.cooldownSeconds() <= 0L) {
			return 0L;
		}
		return Math.round(kit.cooldownSeconds() * 1000.0 * cooldownMultiplier(player));
	}

	/**
	 * Cooldown multiplier for a player: {@code 0.0} for
	 * {@code maliks.kits.cooldown.bypass}, otherwise the lowest configured tier
	 * multiplier the player has, defaulting to {@code 1.0}.
	 */
	public double cooldownMultiplier(UUID player) {
		if (permissions == null) {
			return 1.0;
		}
		if (permissions.has(player, BYPASS_PERMISSION)) {
			return 0.0;
		}
		double best = 1.0;
		for (Map.Entry<String, Double> tier : settings.cooldownTiers().entrySet()) {
			double value = tier.getValue();
			if (value < best && permissions.has(player, TIER_PERMISSION_PREFIX + tier.getKey())) {
				best = value;
			}
		}
		return best;
	}

	/** True when the player has access to claim the kit. */
	public boolean canUse(UUID player, KitDefinition kit) {
		return has(player, USE_PERMISSION) && (kit.permission().isBlank() || has(player, kit.permission()));
	}

	private boolean has(UUID player, String node) {
		return permissions == null || permissions.has(player, node);
	}

	private static String normalize(String kitId) {
		return kitId == null ? "" : kitId.trim().toLowerCase(Locale.ROOT);
	}

	private static String rewardKey(KitDefinition kit) {
		return "kit:" + kit.id();
	}

	private static long remaining(long lastUsed, long now, long cooldownMillis) {
		if (lastUsed < 0L || cooldownMillis <= 0L) {
			return 0L;
		}
		long remaining = lastUsed + cooldownMillis - now;
		return Math.max(0L, remaining);
	}
}
