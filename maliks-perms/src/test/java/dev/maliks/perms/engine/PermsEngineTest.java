package dev.maliks.perms.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.api.perms.PermissionCheck;
import dev.maliks.api.perms.PermissionContext;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.perms.config.PermsSettings;
import dev.maliks.perms.importer.ImportData;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PermsEngineTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private PermsEngine engine;
	private PermsSettings settings;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("perms.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("perms", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		settings = new PermsSettings("lobby-1", "default", "bukkit", true, 10);
		engine = new PermsEngine(storage, settings, clock());
		engine.reload().join();
		engine.ensureDefaultGroup().join();
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	private static Clock clock() {
		return Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneId.of("UTC"));
	}

	@Test
	void defaultGroupAppliesEvenWithoutUserRow() {
		engine.setGroupNode("default", "essentials.spawn", true, Map.of(), 0L).join();
		UUID player = UUID.randomUUID();

		assertThat(engine.check(player, "essentials.spawn", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.TRUE);
		assertThat(engine.check(player, "essentials.fly", PermissionContext.EMPTY))
				.isEqualTo(PermissionCheck.UNDEFINED);
	}

	@Test
	void wildcardInheritanceAndExplicitDeny() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Alice").join();
		engine.createGroup("vip").join();
		engine.setGroupNode("vip", "server.*", true, Map.of(), 0L).join();
		engine.setGroupNode("vip", "server.fly", true, Map.of(), 0L).join();
		engine.addInheritance("default", "vip").join();

		assertThat(engine.has(player, "server.fly")).isTrue();
		assertThat(engine.has(player, "server.heal")).isTrue();
		assertThat(engine.has(player, "other.node")).isFalse();

		engine.setUserNode(player, "server.fly", false, Map.of(), 0L).join();
		assertThat(engine.check(player, "server.fly", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.FALSE);
		assertThat(engine.has(player, "server.fly")).isFalse();
		assertThat(engine.has(player, "server.heal")).isTrue();
	}

	@Test
	void exactNodeBeatsWildcardRegardlessOfInsertionOrder() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Bob").join();
		engine.setGroupNode("default", "foo.*", true, Map.of(), 0L).join();
		engine.setUserNode(player, "foo.bar", false, Map.of(), 0L).join();

		assertThat(engine.check(player, "foo.bar", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.FALSE);
		assertThat(engine.check(player, "foo.baz", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.TRUE);
	}

	@Test
	void contextRestrictsNodeToWorldAndServer() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Carol").join();
		engine.setGroupNode("default", "world.edit", true, Map.of("world", "world_nether"), 0L).join();
		engine.setGroupNode("default", "proxy.command", true, Map.of("server", "lobby-1"), 0L).join();

		assertThat(engine.check(player, "world.edit", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.UNDEFINED);
		assertThat(engine.check(player, "world.edit", PermissionContext.ofWorld("world_nether", null)))
				.isEqualTo(PermissionCheck.TRUE);
		assertThat(engine.check(player, "world.edit", PermissionContext.ofWorld("world", null)))
				.isEqualTo(PermissionCheck.UNDEFINED);
		assertThat(engine.has(player, "proxy.command")).isFalse();
		assertThat(engine.has(player, "proxy.command", new PermissionContext(null, "lobby-1"))).isTrue();
		assertThat(engine.has(player, "proxy.command", new PermissionContext(null, "lobby-2"))).isFalse();
	}

	@Test
	void prefixAndSuffixPreferUserNodesThenHighestWeightGroup() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Dana").join();
		engine.createGroup("vip").join();
		engine.setGroupWeight("vip", 10).join();
		engine.setGroupPrefix("vip", "[VIP] ").join();
		engine.setGroupSuffix("vip", " <gold>*").join();
		engine.createGroup("helper").join();
		engine.setGroupWeight("helper", 5).join();
		engine.setGroupPrefix("helper", "[Helper] ").join();
		engine.addUserGroup(player, "vip").join();
		engine.addUserGroup(player, "helper").join();
		engine.setPrimaryGroup(player, "vip").join();

		assertThat(engine.prefix(player, PermissionContext.EMPTY)).contains("[VIP] ");
		assertThat(engine.suffix(player, PermissionContext.EMPTY)).contains(" <gold>*");
		assertThat(engine.primaryGroup(player)).isEqualTo("vip");
		assertThat(engine.groups(player)).contains("vip", "helper").doesNotContain("default");

		engine.setUserNode(player, "prefix.[Owner] ", true, Map.of(), 0L).join();
		assertThat(engine.prefix(player, PermissionContext.EMPTY)).contains("[Owner] ");
	}

	@Test
	void inheritanceCycleIsRejected() {
		engine.createGroup("a").join();
		engine.createGroup("b").join();
		engine.addInheritance("a", "b").join();

		assertThat(engine.addInheritance("b", "a").join()).isFalse();
		assertThat(engine.addInheritance("a", "a").join()).isFalse();
		assertThat(engine.groupEntry("b").orElseThrow().parents()).isEmpty();
	}

	@Test
	void promoteAndDemoteFollowTrackOrder() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Eve").join();
		for (String group : List.of("helper", "mod", "admin")) {
			engine.createGroup(group).join();
		}
		engine.createTrack("staff").join();
		engine.addTrackGroup("staff", "helper").join();
		engine.addTrackGroup("staff", "mod").join();
		engine.addTrackGroup("staff", "admin").join();

		assertThat(engine.promote(player, "staff").join()).contains("helper");
		assertThat(engine.primaryGroup(player)).isEqualTo("helper");
		assertThat(engine.promote(player, "staff").join()).contains("mod");
		assertThat(engine.promote(player, "staff").join()).contains("admin");
		assertThat(engine.promote(player, "staff").join()).isEmpty();
		assertThat(engine.demote(player, "staff").join()).contains("admin");
		assertThat(engine.primaryGroup(player)).isEqualTo("mod");
		assertThat(engine.groups(player)).doesNotContain("admin");
	}

	@Test
	void secondServerPicksUpChangesThroughVersionSync() {
		PermsEngine other = new PermsEngine(storage, settings, clock());
		other.reload().join();
		assertThat(other.syncIfChanged().join()).isFalse();

		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Frank").join();
		engine.setUserNode(player, "test.node", true, Map.of(), 0L).join();
		assertThat(engine.version()).isGreaterThan(0L);

		assertThat(other.syncIfChanged().join()).isTrue();
		assertThat(other.has(player, "test.node")).isTrue();
		assertThat(other.syncIfChanged().join()).isFalse();
	}

	@Test
	void importDataReplacesExistingRows() {
		engine.createGroup("old").join();
		UUID player = UUID.randomUUID();
		ImportData data = new ImportData(
				List.of(new ImportData.ImportedGroup("vip", "VIP", 20, "[VIP] ", null, Set.of("default"),
						List.of(new StoredNode("vip.*", true, Map.of(), 0L))),
						new ImportData.ImportedGroup("helper", "Helper", 5, null, null, Set.of(), List.of())),
				List.of(new ImportData.ImportedUser(player, "Grace", "vip", Set.of("helper"),
						List.of(new StoredNode("custom.node", true, Map.of("world", "world"), 0L)))));

		engine.importData(data).join();

		assertThat(engine.groupNames()).containsExactlyInAnyOrder("default", "vip", "helper");
		assertThat(engine.has(player, "vip.fly")).isTrue();
		assertThat(engine.has(player, "custom.node", PermissionContext.ofWorld("world", null))).isTrue();
		assertThat(engine.primaryGroup(player)).isEqualTo("vip");
		assertThat(engine.groups(player)).contains("vip", "default", "helper");
	}

	@Test
	void groupHasEvaluatesOnlyGroupNodes() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Henry").join();
		engine.createGroup("builder").join();
		engine.setGroupNode("builder", "build.*", true, Map.of(), 0L).join();
		engine.setUserNode(player, "useronly.node", true, Map.of(), 0L).join();

		assertThat(engine.groupHas("builder", "build.use", PermissionContext.EMPTY)).isEqualTo(PermissionCheck.TRUE);
		assertThat(engine.groupHas("builder", "useronly.node", PermissionContext.EMPTY))
				.isEqualTo(PermissionCheck.UNDEFINED);
		assertThat(engine.groupHas("builder", "other.use", PermissionContext.EMPTY))
				.isEqualTo(PermissionCheck.UNDEFINED);
	}

	@Test
	void nodesCanExpire() {
		UUID player = UUID.randomUUID();
		engine.ensureUser(player, "Ivy").join();
		Clock future = Clock.fixed(Instant.parse("2026-12-17T12:00:00Z"), ZoneId.of("UTC"));
		PermsEngine later = new PermsEngine(storage, settings, future);
		long expiry = Instant.parse("2026-12-16T13:00:00Z").toEpochMilli();
		engine.setUserNode(player, "temp.node", true, Map.of(), expiry).join();
		later.reload().join();

		assertThat(engine.has(player, "temp.node")).isTrue();
		assertThat(later.has(player, "temp.node")).isFalse();
	}
}
