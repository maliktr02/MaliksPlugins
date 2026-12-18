package dev.maliks.jobs.engine;

import dev.maliks.jobs.config.JobsSettings;
import dev.maliks.jobs.config.JobsSettings.Job;
import dev.maliks.jobs.config.JobsSettings.Source;
import dev.maliks.jobs.storage.JobsRepository.Row;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory job progress fed by the Stats activity feed.
 *
 * <p>
 * The engine keeps every hot value in memory: XP accrues per event, money is
 * summed per player and both are handed to {@link Gateways} on {@link #flush}
 * (the plugin drives that from a timer, on quit and on disable). Level-up
 * rewards go through the claim gateway immediately, so a restart can never pay
 * the same level twice. Mutating methods are synchronized; they only ever run
 * on the async event and storage threads, never on the main thread.
 */
public final class JobsEngine {

	/** Storage and money side effects, wired by the plugin. */
	public interface Gateways {

		/** Persists dirty progress rows. */
		void persist(List<Row> rows);

		/** Pays out summed action money for one player. */
		void pay(UUID player, BigDecimal amount);

		/**
		 * Attempts the idempotent claim for a level reward; on success the reward is
		 * paid and {@code notifier} sees the level-up. Implementations own the level-up
		 * announcement whenever money is involved.
		 */
		void levelReward(UUID player, Job job, int level, BigDecimal amount);

		/** Mirrors earned XP into the leaderboard counter of the job. */
		void mirrorXp(UUID player, String job, long xp);

		/** Reports a level-up that carries no money reward. */
		void notifyLevel(UUID player, Job job, int level);
	}

	private static final class Progress {

		private long xp;
		private int level;
		private boolean dirty;

		private Progress(long xp, int level) {
			this.xp = xp;
			this.level = level;
		}
	}

	private final JobsSettings settings;
	private final Gateways gateways;
	private final Map<UUID, Map<String, Progress>> progress = new ConcurrentHashMap<>();
	private final Map<UUID, BigDecimal> pendingMoney = new ConcurrentHashMap<>();
	private final Map<UUID, String> selected = new ConcurrentHashMap<>();
	private final Set<UUID> known = ConcurrentHashMap.newKeySet();

	public JobsEngine(JobsSettings settings, Gateways gateways) {
		this.settings = settings;
		this.gateways = gateways;
	}

	// ------------------------------------------------------------- life cycle

	/** Applies stored rows and the stored selection after login. */
	public synchronized void loadPlayer(UUID player, List<Row> rows, String selection) {
		Map<String, Progress> byJob = progress.computeIfAbsent(player, ignored -> new HashMap<>());
		byJob.clear();
		for (Row row : rows) {
			byJob.put(row.job(), new Progress(row.xp(), row.level()));
		}
		if (selection != null && settings.job(selection).isPresent()) {
			selected.put(player, selection);
		} else {
			selected.remove(player);
		}
		known.add(player);
	}

	/** Drops one player's memory; the caller must {@link #flush} first. */
	public synchronized void forget(UUID player) {
		progress.remove(player);
		pendingMoney.remove(player);
		selected.remove(player);
		known.remove(player);
	}

	// ------------------------------------------------------------------ events

	/** One Stats increment from the activity feed; safe from any thread. */
	public void onIncrement(UUID player, String counter, long delta) {
		if (counter.startsWith(settings.mirrorPrefix()) || delta <= 0 || !known.contains(player)) {
			return;
		}
		String jobId = selected.get(player);
		if (jobId == null) {
			return;
		}
		Job job = settings.job(jobId).orElse(null);
		if (job == null) {
			return;
		}
		Source source = job.sourceFor(counter);
		if (source == null) {
			return;
		}
		award(player, job, source, delta);
	}

	private synchronized void award(UUID player, Job job, Source source, long delta) {
		Progress progress = this.progress.computeIfAbsent(player, ignored -> new HashMap<>()).computeIfAbsent(job.id(),
				ignored -> new Progress(0, 0));
		progress.xp += source.xp() * delta;
		progress.dirty = true;
		gateways.mirrorXp(player, job.id(), source.xp() * delta);

		while (!job.atMax(progress.level) && progress.xp >= job.xpToNext(progress.level)) {
			progress.xp -= job.xpToNext(progress.level);
			progress.level++;
			if (job.levelUpMoney().signum() > 0) {
				gateways.levelReward(player, job, progress.level, job.levelUpMoney());
			} else {
				gateways.notifyLevel(player, job, progress.level);
			}
			progress.dirty = true;
		}
		if (job.atMax(progress.level)) {
			progress.xp = 0;
		}

		if (source.money().signum() > 0) {
			double multiplier = 1 + job.payMultiplierPerLevel() * progress.level;
			BigDecimal gain = source.money().multiply(BigDecimal.valueOf(delta))
					.multiply(BigDecimal.valueOf(multiplier)).setScale(2, RoundingMode.HALF_UP);
			pendingMoney.merge(player, gain, BigDecimal::add);
		}
	}

	// ------------------------------------------------------------- selection

	/**
	 * Selects a job for the player; the caller checked it exists and is unlocked.
	 */
	public synchronized void select(UUID player, String jobId) {
		known.add(player);
		selected.put(player, jobId);
	}

	/** Clears the player's job. */
	public synchronized void leave(UUID player) {
		selected.remove(player);
	}

	public String jobOf(UUID player) {
		return selected.get(player);
	}

	/** Current XP and level of one job, zero when untouched. */
	public synchronized long[] progressOf(UUID player, String jobId) {
		Map<String, Progress> byJob = progress.get(player);
		Progress one = byJob == null ? null : byJob.get(jobId);
		return new long[]{one == null ? 0 : one.level, one == null ? 0 : one.xp};
	}

	/** Admin rewrite: sets the XP and recomputes the level from the curve. */
	public synchronized void setCheat(UUID player, String jobId, long xp) {
		Job job = settings.job(jobId).orElseThrow();
		Progress progress = this.progress.computeIfAbsent(player, ignored -> new HashMap<>()).computeIfAbsent(jobId,
				ignored -> new Progress(0, 0));
		progress.xp = Math.max(0, xp);
		progress.level = 0;
		while (!job.atMax(progress.level) && progress.xp >= job.xpToNext(progress.level)) {
			progress.xp -= job.xpToNext(progress.level);
			progress.level++;
		}
		progress.dirty = true;
	}

	// ------------------------------------------------------------------- flush

	/** Persists dirty rows, pays summed money and reports what was written. */
	public synchronized List<Row> flush() {
		List<Row> rows = new ArrayList<>();
		for (Map.Entry<UUID, Map<String, Progress>> byJob : progress.entrySet()) {
			for (Map.Entry<String, Progress> entry : byJob.getValue().entrySet()) {
				if (entry.getValue().dirty) {
					rows.add(new Row(byJob.getKey(), entry.getKey(), entry.getValue().xp, entry.getValue().level));
					entry.getValue().dirty = false;
				}
			}
		}
		if (!rows.isEmpty()) {
			gateways.persist(rows);
		}
		for (UUID player : Set.copyOf(pendingMoney.keySet())) {
			BigDecimal amount = pendingMoney.remove(player);
			if (amount != null && amount.signum() > 0) {
				gateways.pay(player, amount);
			}
		}
		return List.copyOf(rows);
	}

	/**
	 * Persists one player's dirty rows and pays their pending money (quit path).
	 */
	public synchronized List<Row> flush(UUID player) {
		List<Row> rows = new ArrayList<>();
		Map<String, Progress> byJob = progress.remove(player);
		if (byJob != null) {
			for (Map.Entry<String, Progress> entry : byJob.entrySet()) {
				if (entry.getValue().dirty) {
					rows.add(new Row(player, entry.getKey(), entry.getValue().xp, entry.getValue().level));
				}
			}
		}
		if (!rows.isEmpty()) {
			gateways.persist(rows);
		}
		BigDecimal amount = pendingMoney.remove(player);
		if (amount != null && amount.signum() > 0) {
			gateways.pay(player, amount);
		}
		return List.copyOf(rows);
	}

	/** Every player the engine tracks (loaded this session). */
	public Set<UUID> trackedPlayers() {
		return Set.copyOf(known);
	}

	/** Recomputes which bonus permissions a player should currently hold. */
	public synchronized List<String> bonusPermissions(UUID player) {
		String jobId = selected.get(player);
		if (jobId == null) {
			return List.of();
		}
		Job job = settings.job(jobId).orElse(null);
		if (job == null) {
			return List.of();
		}
		return job.permissionsAt((int) progressOf(player, jobId)[0]);
	}

	/** Jobs currently relevant for permission attachments: player → job id. */
	public Map<UUID, String> selections() {
		return Map.copyOf(selected);
	}

	/** Players tracked at enable time (used to re-apply attachments on reload). */
	public Set<UUID> playersWithSelection() {
		Set<UUID> players = new HashSet<>();
		players.addAll(selected.keySet());
		return players;
	}
}
