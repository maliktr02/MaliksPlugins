package dev.maliks.kits.api;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Public API of MaliksKits, available through Core's service registry:
 *
 * <pre>{@code
 * KitService kits = api.services().find(KitService.class).orElse(null);
 * kits.claim(player.getUniqueId(), "starter").thenAccept(result -> ...);
 * }</pre>
 */
public interface KitService {

	/** Configured kit ids in configuration order. */
	Set<String> kitIds();

	boolean exists(String kitId);

	/**
	 * Claim state of one kit for a player. Unknown kits return a ready, zeroed
	 * status.
	 */
	CompletableFuture<KitStatus> status(UUID player, String kitId);

	/** Claim states of every configured kit for a player, keyed by kit id. */
	CompletableFuture<Map<String, KitStatus>> statuses(UUID player);

	/**
	 * Attempts to claim a kit. The claim is recorded before the kit is handed out;
	 * the returned future completes after the ledger or cooldown update, while the
	 * items themselves are given on the main thread by the plugin's grant sink.
	 */
	CompletableFuture<KitClaimResult> claim(UUID player, String kitId);

	/** Clears the cooldown and one-time claim for one kit of a player. */
	CompletableFuture<Void> reset(UUID player, String kitId);

	/** Clears every cooldown and one-time claim for a player. */
	CompletableFuture<Void> resetAll(UUID player);
}
