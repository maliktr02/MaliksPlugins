package dev.maliks.perms.engine;

import dev.maliks.api.MaliksStorage;
import dev.maliks.api.perms.GroupData;
import dev.maliks.api.perms.PermissionCheck;
import dev.maliks.api.perms.PermissionContext;
import dev.maliks.api.perms.PermsService;
import dev.maliks.perms.config.PermsSettings;
import dev.maliks.perms.importer.ImportData;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Permission resolution engine with an in-memory snapshot.
 *
 * <p>
 * Every read is a lock-free snapshot read. Every write goes to the database,
 * bumps the shared version row and replaces the snapshot, so all servers see
 * the same state after their next sync poll.
 */
public final class PermsEngine implements PermsService {

	private static final String HOLDER_GROUP = "group";
	private static final String HOLDER_USER = "user";

	private final PermsRepository repository;
	private final Clock clock;
	private volatile PermsSettings settings;
	private volatile PermsSnapshot snapshot = PermsSnapshot.empty();
	private final AtomicReference<Long> version = new AtomicReference<>(0L);

	public PermsEngine(MaliksStorage storage, PermsSettings settings, Clock clock) {
		this.repository = new PermsRepository(Objects.requireNonNull(storage, "storage"));
		this.settings = Objects.requireNonNull(settings, "settings");
		this.clock = Objects.requireNonNull(clock, "clock");
	}

	public PermsSettings settings() {
		return settings;
	}

	public void configure(PermsSettings settings) {
		this.settings = Objects.requireNonNull(settings, "settings");
	}

	public long version() {
		return version.get();
	}

	public PermsSnapshot snapshot() {
		return snapshot;
	}

	// ------------------------------------------------------------------
	// Loading and sync
	// ------------------------------------------------------------------

	@Override
	public CompletableFuture<Void> reload() {
		return repository.loadSnapshot().thenCombine(repository.version(), (loaded, dbVersion) -> {
			snapshot = loaded;
			version.set(dbVersion);
			return null;
		});
	}

	/** Reloads only when the shared version row changed. */
	public CompletableFuture<Boolean> syncIfChanged() {
		return repository.version().thenCompose(dbVersion -> {
			if (dbVersion.equals(version.get())) {
				return CompletableFuture.completedFuture(false);
			}
			return reload().thenApply(ignored -> true);
		});
	}

	/** Creates the configured default group when it does not exist yet. */
	public CompletableFuture<Void> ensureDefaultGroup() {
		String name = settings.defaultGroup();
		if (snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(null);
		}
		return repository.insertGroup(name, name).thenCompose(this::finishMutation);
	}

	// ------------------------------------------------------------------
	// Reads
	// ------------------------------------------------------------------

	@Override
	public PermissionCheck check(UUID player, String permission, PermissionContext context) {
		if (permission == null || permission.isBlank()) {
			return PermissionCheck.UNDEFINED;
		}
		PermsSnapshot current = snapshot;
		UserEntry user = player == null ? null : current.users().get(player);
		String normalized = permission.trim().toLowerCase(Locale.ROOT);
		return evaluate(collectNodes(current, user, true), normalized, orEmpty(context), clock.millis());
	}

	/** Checks a permission against a group's nodes and its inherited groups. */
	public PermissionCheck groupHas(String groupName, String permission, PermissionContext context) {
		if (permission == null || permission.isBlank()) {
			return PermissionCheck.UNDEFINED;
		}
		PermsSnapshot current = snapshot;
		GroupEntry group = current.groups().get(normalize(groupName));
		if (group == null) {
			return PermissionCheck.UNDEFINED;
		}
		Set<String> visited = new LinkedHashSet<>();
		List<StoredNode> nodes = new ArrayList<>();
		collectGroupNodes(current, group.name(), nodes, visited);
		return evaluate(nodes, permission.trim().toLowerCase(Locale.ROOT), orEmpty(context), clock.millis());
	}

	@Override
	public Optional<String> prefix(UUID player, PermissionContext context) {
		return meta(player, context, "prefix.");
	}

	@Override
	public Optional<String> suffix(UUID player, PermissionContext context) {
		return meta(player, context, "suffix.");
	}

	private Optional<String> meta(UUID player, PermissionContext context, String nodePrefix) {
		PermsSnapshot current = snapshot;
		UserEntry user = player == null ? null : current.users().get(player);
		PermissionContext resolved = orEmpty(context);
		long now = clock.millis();
		boolean prefix = nodePrefix.equals("prefix.");
		String best = null;
		long bestScore = Long.MIN_VALUE;

		if (user != null) {
			for (StoredNode node : user.nodes()) {
				MetaCandidate candidate = metaCandidate(node, nodePrefix, resolved, now, Long.MAX_VALUE / 2);
				if (candidate != null && candidate.score() > bestScore) {
					bestScore = candidate.score();
					best = candidate.text();
				}
			}
		}
		Set<String> groups = effectiveGroups(current, user);
		for (String groupName : groups) {
			GroupEntry group = current.groups().get(groupName);
			if (group == null) {
				continue;
			}
			String column = prefix ? group.prefix() : group.suffix();
			if (column != null && !column.isBlank()) {
				long score = (long) group.weight() * 1000L;
				if (score > bestScore) {
					bestScore = score;
					best = column;
				}
			}
			for (StoredNode node : group.nodes()) {
				MetaCandidate candidate = metaCandidate(node, nodePrefix, resolved, now, (long) group.weight() * 1000L);
				if (candidate != null && candidate.score() > bestScore) {
					bestScore = candidate.score();
					best = candidate.text();
				}
			}
		}
		return Optional.ofNullable(best);
	}

	private static MetaCandidate metaCandidate(StoredNode node, String nodePrefix, PermissionContext context, long now,
			long baseScore) {
		String key = node.key().toLowerCase(Locale.ROOT);
		if (!node.value() || !node.active(now) || !context.matches(node.context()) || !key.startsWith(nodePrefix)) {
			return null;
		}
		String text = node.key().substring(nodePrefix.length());
		if (text.isBlank()) {
			return null;
		}
		return new MetaCandidate(text, baseScore + 1 + key.length());
	}

	@Override
	public String primaryGroup(UUID player) {
		PermsSnapshot current = snapshot;
		UserEntry user = player == null ? null : current.users().get(player);
		if (user == null || user.primaryGroup() == null || user.primaryGroup().isBlank()) {
			return settings.defaultGroup();
		}
		return user.primaryGroup();
	}

	@Override
	public Set<String> groups(UUID player) {
		PermsSnapshot current = snapshot;
		UserEntry user = player == null ? null : current.users().get(player);
		return Set.copyOf(effectiveGroups(current, user));
	}

	@Override
	public Optional<GroupData> group(String name) {
		GroupEntry entry = snapshot.groups().get(normalize(name));
		if (entry == null) {
			return Optional.empty();
		}
		return Optional.of(new GroupData(entry.name(), entry.displayName(), entry.weight(), entry.prefix(),
				entry.suffix(), entry.parents()));
	}

	@Override
	public Set<String> groupNames() {
		return Set.copyOf(snapshot.groups().keySet());
	}

	/** Group entry for admin commands. */
	public Optional<GroupEntry> groupEntry(String name) {
		return Optional.ofNullable(snapshot.groups().get(normalize(name)));
	}

	public Optional<TrackEntry> trackEntry(String name) {
		return Optional.ofNullable(snapshot.tracks().get(normalize(name)));
	}

	public Optional<UserEntry> userEntry(UUID uuid) {
		return Optional.ofNullable(snapshot.users().get(uuid));
	}

	/** Looks up a loaded player id by username (case-insensitive). */
	public Optional<UUID> findUserId(String username) {
		if (username == null || username.isBlank()) {
			return Optional.empty();
		}
		for (UserEntry user : snapshot.users().values()) {
			if (user.username() != null && user.username().equalsIgnoreCase(username)) {
				return Optional.of(user.uuid());
			}
		}
		return Optional.empty();
	}

	// ------------------------------------------------------------------
	// Group mutations
	// ------------------------------------------------------------------

	public CompletableFuture<Boolean> createGroup(String groupName) {
		String name = normalize(groupName);
		if (name.isEmpty() || snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.insertGroup(name, name).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> deleteGroup(String groupName) {
		String name = normalize(groupName);
		if (!snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.deleteGroup(name).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setGroupWeight(String groupName, int weight) {
		String name = normalize(groupName);
		if (!snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.updateGroupWeight(name, weight).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setGroupPrefix(String groupName, String prefix) {
		String name = normalize(groupName);
		if (!snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		String value = prefix == null || prefix.isBlank() ? null : prefix;
		return repository.updateGroupPrefix(name, value).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setGroupSuffix(String groupName, String suffix) {
		String name = normalize(groupName);
		if (!snapshot.groups().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		String value = suffix == null || suffix.isBlank() ? null : suffix;
		return repository.updateGroupSuffix(name, value).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> addInheritance(String groupName, String parentName) {
		String group = normalize(groupName);
		String parent = normalize(parentName);
		PermsSnapshot current = snapshot;
		if (!current.groups().containsKey(group) || !current.groups().containsKey(parent)) {
			return CompletableFuture.completedFuture(false);
		}
		if (group.equals(parent) || current.groups().get(group).parents().contains(parent)
				|| wouldCycle(current, group, parent)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.insertInheritance(group, parent).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> removeInheritance(String groupName, String parentName) {
		String group = normalize(groupName);
		String parent = normalize(parentName);
		GroupEntry entry = snapshot.groups().get(group);
		if (entry == null || !entry.parents().contains(parent)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.deleteInheritance(group, parent).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setGroupNode(String groupName, String node, boolean value,
			Map<String, String> context, long expiresAt) {
		String group = normalize(groupName);
		String key = normalizeNode(node);
		if (key.isEmpty() || !snapshot.groups().containsKey(group)) {
			return CompletableFuture.completedFuture(false);
		}
		StoredNode stored = new StoredNode(key, value, context, Math.max(0L, expiresAt));
		return repository.upsertNode(HOLDER_GROUP, group, stored).thenCompose(this::finishMutation)
				.thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> removeGroupNode(String groupName, String node, Map<String, String> context) {
		String group = normalize(groupName);
		String key = normalizeNode(node);
		if (key.isEmpty() || !snapshot.groups().containsKey(group)) {
			return CompletableFuture.completedFuture(false);
		}
		String encoded = StoredNode.ContextCodec.encode(context);
		return repository.deleteNode(HOLDER_GROUP, group, key, encoded).thenCompose(this::finishMutation)
				.thenApply(ignored -> true);
	}

	// ------------------------------------------------------------------
	// User mutations
	// ------------------------------------------------------------------

	public CompletableFuture<Void> ensureUser(UUID uuid, String username) {
		if (snapshot.users().containsKey(uuid)) {
			return CompletableFuture.completedFuture(null);
		}
		return repository.ensurePlayer(uuid, username, clock.millis()).thenCompose(this::finishMutation);
	}

	public CompletableFuture<Boolean> addUserGroup(UUID uuid, String groupName) {
		String group = normalize(groupName);
		if (!snapshot.groups().containsKey(group) || !snapshot.users().containsKey(uuid)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.insertUserGroup(uuid, group).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> removeUserGroup(UUID uuid, String groupName) {
		String group = normalize(groupName);
		UserEntry user = snapshot.users().get(uuid);
		if (user == null || !user.groups().contains(group)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.deleteUserGroup(uuid, group).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setPrimaryGroup(UUID uuid, String groupName) {
		String group = normalize(groupName);
		if (!snapshot.groups().containsKey(group) || !snapshot.users().containsKey(uuid)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.setPrimaryGroup(uuid, group).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> setUserNode(UUID uuid, String node, boolean value, Map<String, String> context,
			long expiresAt) {
		String key = normalizeNode(node);
		if (key.isEmpty() || !snapshot.users().containsKey(uuid)) {
			return CompletableFuture.completedFuture(false);
		}
		StoredNode stored = new StoredNode(key, value, context, Math.max(0L, expiresAt));
		return repository.upsertNode(HOLDER_USER, uuid.toString(), stored).thenCompose(this::finishMutation)
				.thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> removeUserNode(UUID uuid, String node, Map<String, String> context) {
		String key = normalizeNode(node);
		if (key.isEmpty() || !snapshot.users().containsKey(uuid)) {
			return CompletableFuture.completedFuture(false);
		}
		String encoded = StoredNode.ContextCodec.encode(context);
		return repository.deleteNode(HOLDER_USER, uuid.toString(), key, encoded).thenCompose(this::finishMutation)
				.thenApply(ignored -> true);
	}

	// ------------------------------------------------------------------
	// Tracks
	// ------------------------------------------------------------------

	public CompletableFuture<Boolean> createTrack(String trackName) {
		String name = normalize(trackName);
		if (name.isEmpty() || snapshot.tracks().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.insertTrack(name).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> deleteTrack(String trackName) {
		String name = normalize(trackName);
		if (!snapshot.tracks().containsKey(name)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.deleteTrack(name).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> addTrackGroup(String trackName, String groupName) {
		String track = normalize(trackName);
		String group = normalize(groupName);
		TrackEntry entry = snapshot.tracks().get(track);
		if (entry == null || !snapshot.groups().containsKey(group) || entry.groups().contains(group)) {
			return CompletableFuture.completedFuture(false);
		}
		int position = entry.groups().size() + 1;
		return repository.insertTrackGroup(track, group, position).thenCompose(this::finishMutation)
				.thenApply(ignored -> true);
	}

	public CompletableFuture<Boolean> removeTrackGroup(String trackName, String groupName) {
		String track = normalize(trackName);
		String group = normalize(groupName);
		TrackEntry entry = snapshot.tracks().get(track);
		if (entry == null || !entry.groups().contains(group)) {
			return CompletableFuture.completedFuture(false);
		}
		return repository.deleteTrackGroup(track, group).thenCompose(this::finishMutation).thenApply(ignored -> true);
	}

	public CompletableFuture<Optional<String>> promote(UUID uuid, String trackName) {
		PermsSnapshot current = snapshot;
		TrackEntry track = current.tracks().get(normalize(trackName));
		UserEntry user = current.users().get(uuid);
		if (track == null || user == null || track.groups().isEmpty()) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		Set<String> held = new HashSet<>(user.groups());
		if (user.primaryGroup() != null) {
			held.add(user.primaryGroup());
		}
		String next = null;
		for (String group : track.groups()) {
			if (!held.contains(group)) {
				next = group;
				break;
			}
		}
		if (next == null) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		String promoted = next;
		CompletableFuture<Void> work = repository.insertUserGroup(uuid, promoted)
				.thenCompose(ignored -> repository.setPrimaryGroup(uuid, promoted));
		return work.thenCompose(this::finishMutation).thenApply(ignored -> Optional.of(promoted));
	}

	public CompletableFuture<Optional<String>> demote(UUID uuid, String trackName) {
		PermsSnapshot current = snapshot;
		TrackEntry track = current.tracks().get(normalize(trackName));
		UserEntry user = current.users().get(uuid);
		if (track == null || user == null || track.groups().isEmpty()) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		int highest = -1;
		for (int index = 0; index < track.groups().size(); index++) {
			String group = track.groups().get(index);
			if (user.groups().contains(group) || group.equals(user.primaryGroup())) {
				highest = index;
			}
		}
		if (highest < 0) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		String removed = track.groups().get(highest);
		String previous = highest > 0 ? track.groups().get(highest - 1) : settings.defaultGroup();
		CompletableFuture<Void> work = repository.deleteUserGroup(uuid, removed)
				.thenCompose(ignored -> repository.setPrimaryGroup(uuid, previous));
		return work.thenCompose(this::finishMutation).thenApply(ignored -> Optional.of(removed));
	}

	// ------------------------------------------------------------------
	// Import
	// ------------------------------------------------------------------

	public CompletableFuture<Void> importData(ImportData data) {
		return repository.replaceAll(data, clock.millis()).thenCompose(this::finishMutation)
				.thenCompose(ignored -> ensureDefaultGroup());
	}

	// ------------------------------------------------------------------
	// Internals
	// ------------------------------------------------------------------

	private CompletableFuture<Void> finishMutation(Object ignoredResult) {
		return repository.bumpVersion(clock.millis())
				.thenCompose(newVersion -> repository.loadSnapshot().thenApply(loaded -> {
					snapshot = loaded;
					version.set(newVersion);
					return null;
				}));
	}

	private List<StoredNode> collectNodes(PermsSnapshot snapshot, UserEntry user, boolean includeUser) {
		List<StoredNode> nodes = new ArrayList<>();
		if (includeUser && user != null) {
			nodes.addAll(user.nodes());
		}
		Set<String> visited = new LinkedHashSet<>();
		for (String group : effectiveGroups(snapshot, user)) {
			collectGroupNodes(snapshot, group, nodes, visited);
		}
		return nodes;
	}

	private static void collectGroupNodes(PermsSnapshot snapshot, String groupName, List<StoredNode> nodes,
			Set<String> visited) {
		String name = normalize(groupName);
		if (name.isEmpty() || !visited.add(name)) {
			return;
		}
		GroupEntry group = snapshot.groups().get(name);
		if (group == null) {
			return;
		}
		nodes.addAll(group.nodes());
		for (String parent : group.parents()) {
			collectGroupNodes(snapshot, parent, nodes, visited);
		}
	}

	private Set<String> effectiveGroups(PermsSnapshot current, UserEntry user) {
		Set<String> result = new LinkedHashSet<>();
		Set<String> visited = new HashSet<>();
		String primary = user != null && user.primaryGroup() != null && !user.primaryGroup().isBlank()
				? user.primaryGroup()
				: settings.defaultGroup();
		addGroupWithParents(current, primary, result, visited);
		if (user != null) {
			for (String group : user.groups()) {
				addGroupWithParents(current, group, result, visited);
			}
		}
		return result;
	}

	private static void addGroupWithParents(PermsSnapshot snapshot, String groupName, Set<String> result,
			Set<String> visited) {
		String name = normalize(groupName);
		if (name.isEmpty() || !visited.add(name)) {
			return;
		}
		GroupEntry group = snapshot.groups().get(name);
		if (group == null) {
			return;
		}
		result.add(name);
		for (String parent : group.parents()) {
			addGroupWithParents(snapshot, parent, result, visited);
		}
	}

	private static boolean wouldCycle(PermsSnapshot snapshot, String group, String candidateParent) {
		return reaches(snapshot, candidateParent, group, new HashSet<>());
	}

	private static boolean reaches(PermsSnapshot snapshot, String current, String target, Set<String> visited) {
		if (current.equals(target)) {
			return true;
		}
		if (!visited.add(current)) {
			return false;
		}
		GroupEntry entry = snapshot.groups().get(current);
		if (entry == null) {
			return false;
		}
		for (String parent : entry.parents()) {
			if (reaches(snapshot, parent, target, visited)) {
				return true;
			}
		}
		return false;
	}

	private static PermissionCheck evaluate(List<StoredNode> nodes, String permission, PermissionContext context,
			long now) {
		PermissionCheck result = PermissionCheck.UNDEFINED;
		int bestScore = Integer.MIN_VALUE;
		for (StoredNode node : nodes) {
			if (!node.active(now) || !context.matches(node.context())) {
				continue;
			}
			String key = node.key().toLowerCase(Locale.ROOT);
			if (!matches(key, permission)) {
				continue;
			}
			int score = key.equals(permission) ? 10_000 + key.length() : key.length();
			if (score > bestScore) {
				bestScore = score;
				result = node.value() ? PermissionCheck.TRUE : PermissionCheck.FALSE;
			} else if (score == bestScore && !node.value()) {
				result = PermissionCheck.FALSE;
			}
		}
		return result;
	}

	/** Wildcard-aware node match: {@code *}, {@code foo.*} and {@code foo*}. */
	public static boolean matches(String nodeKey, String permission) {
		if (nodeKey.equals(permission) || nodeKey.equals("*")) {
			return true;
		}
		if (nodeKey.endsWith(".*")) {
			return permission.startsWith(nodeKey.substring(0, nodeKey.length() - 1));
		}
		if (nodeKey.endsWith("*")) {
			return permission.startsWith(nodeKey.substring(0, nodeKey.length() - 1));
		}
		return false;
	}

	private static PermissionContext orEmpty(PermissionContext context) {
		return context == null ? PermissionContext.EMPTY : context;
	}

	private static String normalize(String raw) {
		return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
	}

	public static String normalizeNode(String raw) {
		if (raw == null) {
			return "";
		}
		String stripped = raw.stripLeading();
		String lower = stripped.toLowerCase(Locale.ROOT);
		if (lower.startsWith("prefix.")) {
			return "prefix." + stripped.substring("prefix.".length());
		}
		if (lower.startsWith("suffix.")) {
			return "suffix." + stripped.substring("suffix.".length());
		}
		return lower.trim();
	}

	private static String blankToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

	private record MetaCandidate(String text, long score) {
	}
}
