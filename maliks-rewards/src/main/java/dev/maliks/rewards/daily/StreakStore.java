package dev.maliks.rewards.daily;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Stores the last daily period and streak length per player. */
public interface StreakStore {

	CompletableFuture<StreakState> load(UUID player);

	CompletableFuture<Void> save(UUID player, int streak, String lastPeriod, long updatedAt);

	CompletableFuture<Void> reset(UUID player);
}
