package dev.maliks.perms.importer;

import dev.maliks.perms.engine.StoredNode;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Reads groups, users, nodes and inheritance from LuckPerms through its public
 * API using reflection.
 *
 * <p>
 * There is no compile-time dependency on LuckPerms; if the plugin is absent or
 * its API changes, {@link #read()} throws and the caller reports the failure
 * without touching existing data.
 */
public final class LuckPermsImporter {

	private static final long TIMEOUT_SECONDS = 30L;

	public ImportData read() throws Exception {
		Class<?> provider = Class.forName("net.luckperms.api.LuckPermsProvider");
		Object luckPerms = provider.getMethod("get").invoke(null);
		Object groupManager = call(luckPerms, "getGroupManager");
		Object userManager = call(luckPerms, "getUserManager");

		Collection<?> groups = loadAll(groupManager, "loadAllGroups", "getLoadedGroups");
		Collection<?> users = loadAll(userManager, "loadAllUsers", "getLoadedUsers");

		List<ImportData.ImportedGroup> importedGroups = new ArrayList<>();
		for (Object group : groups) {
			String name = String.valueOf(call(group, "getName"));
			int weight = toInt(callOptional(group, "getWeight"), 0);
			String displayName = stringOrNull(callOptional(group, "getDisplayName"));
			if (displayName == null || displayName.isBlank()) {
				displayName = name;
			}
			String prefix = metaValue(group, "getPrefix");
			String suffix = metaValue(group, "getSuffix");
			Set<String> parents = new LinkedHashSet<>();
			List<StoredNode> nodes = convertNodes(group, parents);
			importedGroups.add(new ImportData.ImportedGroup(name, displayName, weight, prefix, suffix, parents, nodes));
		}

		List<ImportData.ImportedUser> importedUsers = new ArrayList<>();
		for (Object user : users) {
			UUID uuid = (UUID) call(user, "getUniqueId");
			String username = stringOrNull(callOptional(user, "getUsername"));
			if (username == null) {
				username = uuid.toString().substring(0, 8);
			}
			String primaryGroup = stringOrNull(callOptional(user, "getPrimaryGroup"));
			Set<String> memberships = new LinkedHashSet<>();
			List<StoredNode> nodes = convertNodes(user, memberships);
			String prefix = metaValue(user, "getPrefix");
			if (prefix != null && !prefix.isBlank()) {
				nodes.add(new StoredNode("prefix." + prefix, true, Map.of(), 0L));
			}
			String suffix = metaValue(user, "getSuffix");
			if (suffix != null && !suffix.isBlank()) {
				nodes.add(new StoredNode("suffix." + suffix, true, Map.of(), 0L));
			}
			importedUsers.add(new ImportData.ImportedUser(uuid, username, primaryGroup, memberships, nodes));
		}

		return new ImportData(importedGroups, importedUsers);
	}

	private static Collection<?> loadAll(Object manager, String loadMethod, String readMethod) throws Exception {
		Object loaded;
		Method load = findMethod(manager.getClass(), loadMethod);
		if (load != null) {
			loaded = await(load.invoke(manager));
			Collection<?> fromLoad = asCollection(loaded);
			if (fromLoad != null && !fromLoad.isEmpty()) {
				return fromLoad;
			}
		}
		Object read = call(manager, readMethod);
		Collection<?> collection = asCollection(read);
		return collection == null ? List.of() : collection;
	}

	private static Collection<?> asCollection(Object value) {
		if (value instanceof Map<?, ?> map) {
			return new ArrayList<>(map.values());
		}
		if (value instanceof Collection<?> collection) {
			return collection;
		}
		return null;
	}

	private static Object await(Object value) throws Exception {
		if (value instanceof Future<?> future) {
			return future.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
		}
		return value;
	}

	private static List<StoredNode> convertNodes(Object holder, Set<String> groups) throws Exception {
		Object nodeMap = call(holder, "getNodes");
		List<Object> nodes = new ArrayList<>();
		Object map = tryCall(nodeMap, "toMap");
		if (map instanceof Map<?, ?> nodeValues) {
			nodes.addAll(nodeValues.keySet());
		} else {
			Object set = tryCall(nodeMap, "asSet");
			if (set instanceof Collection<?> collection) {
				nodes.addAll(collection);
			}
		}
		List<StoredNode> result = new ArrayList<>();
		for (Object node : nodes) {
			String key = String.valueOf(call(node, "getKey"));
			boolean value = Boolean.TRUE.equals(call(node, "getValue"));
			Map<String, String> context = nodeContext(node);
			if (key.startsWith("group.") && value) {
				groups.add(key.substring("group.".length()));
				continue;
			}
			result.add(new StoredNode(key, value, context, 0L));
		}
		return result;
	}

	private static Map<String, String> nodeContext(Object node) {
		Map<String, String> context = new LinkedHashMap<>();
		try {
			Object contexts = call(node, "getContexts");
			Object raw = tryCall(contexts, "toMap");
			if (raw instanceof Map<?, ?> map) {
				for (Map.Entry<?, ?> entry : map.entrySet()) {
					if (entry.getKey() != null && entry.getValue() != null) {
						context.put(entry.getKey().toString(), entry.getValue().toString());
					}
				}
				return context;
			}
			if (contexts instanceof Iterable<?> iterable) {
				for (Object entry : iterable) {
					Object key = callOptional(entry, "getKey");
					Object value = callOptional(entry, "getValue");
					if (key != null && value != null) {
						context.put(key.toString(), value.toString());
					}
				}
			}
		} catch (Exception ignored) {
			// Contexts are best-effort; the node is still imported without them.
		}
		return context;
	}

	private static String metaValue(Object holder, String method) {
		String direct = stringOrNull(callOptional(holder, method));
		if (direct != null) {
			return direct;
		}
		Object cached = callOptional(holder, "getCachedData");
		if (cached == null) {
			return null;
		}
		Object meta = callOptional(cached, "getMetaData");
		return meta == null ? null : stringOrNull(callOptional(meta, method));
	}

	private static String stringOrNull(Object value) {
		return value == null ? null : value.toString();
	}

	private static int toInt(Object value, int fallback) {
		return value instanceof Number number ? number.intValue() : fallback;
	}

	private static Object call(Object target, String method) throws Exception {
		Method resolved = findMethod(target.getClass(), method);
		if (resolved == null) {
			throw new NoSuchMethodException(target.getClass().getName() + "." + method + "()");
		}
		return resolved.invoke(target);
	}

	private static Object callOptional(Object target, String method) {
		try {
			return tryCall(target, method);
		} catch (Exception exception) {
			return null;
		}
	}

	private static Object tryCall(Object target, String method) throws Exception {
		Method resolved = findMethod(target.getClass(), method);
		return resolved == null ? null : resolved.invoke(target);
	}

	private static Method findMethod(Class<?> type, String name) {
		for (Class<?> current = type; current != null; current = current.getSuperclass()) {
			try {
				Method method = current.getMethod(name);
				if (Modifier.isPublic(method.getModifiers())) {
					trySetAccessible(method);
					return method;
				}
			} catch (NoSuchMethodException ignored) {
				// Continue with interfaces and superclasses.
			}
			for (Class<?> iface : current.getInterfaces()) {
				Method method = findMethod(iface, name);
				if (method != null) {
					return method;
				}
			}
		}
		return null;
	}

	private static void trySetAccessible(Method method) {
		try {
			if (!Modifier.isPublic(method.getDeclaringClass().getModifiers())) {
				method.setAccessible(true);
			}
		} catch (RuntimeException ignored) {
			// If access fails, invoke will report the error to the caller.
		}
	}
}
