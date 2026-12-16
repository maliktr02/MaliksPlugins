package dev.maliks.teleport.storage;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import dev.maliks.api.Migration;
import dev.maliks.core.common.storage.DatabaseFactory;
import dev.maliks.core.common.storage.DatabaseSettings;
import dev.maliks.core.common.storage.JdbcStorage;
import dev.maliks.teleport.api.Home;
import dev.maliks.teleport.api.SpawnPoint;
import dev.maliks.teleport.api.Warp;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeleportRepositoryTest {

	@TempDir
	Path tempDir;

	private HikariDataSource dataSource;
	private JdbcStorage storage;
	private TeleportRepository repository;

	@BeforeEach
	void setUp() {
		dataSource = DatabaseFactory.create(DatabaseSettings.sqlite(tempDir.resolve("teleport.db")));
		storage = new JdbcStorage(dataSource, "sqlite", 4);
		storage.applyMigrations("teleport", getClass().getClassLoader(),
				List.of(new Migration(1, "db/sqlite/V1__init.sql")));
		repository = new TeleportRepository(storage);
	}

	@AfterEach
	void tearDown() {
		storage.close();
		dataSource.close();
	}

	@Test
	void homesRespectTheLimitButAllowUpdates() {
		UUID owner = UUID.randomUUID();
		Home first = home(owner, "base", 10.0);
		Home second = home(owner, "mine", 20.0);
		Home third = home(owner, "farm", 30.0);

		assertThat(repository.saveHome(first, 2).join()).isTrue();
		assertThat(repository.saveHome(second, 2).join()).isTrue();
		assertThat(repository.saveHome(third, 2).join()).isFalse();
		assertThat(repository.saveHome(home(owner, "base", 99.0), 2).join()).isTrue();

		List<Home> homes = repository.homes(owner).join();
		assertThat(homes).extracting(Home::name).containsExactly("base", "mine");
		assertThat(homes.getFirst().x()).isEqualTo(99.0);
		assertThat(repository.countHomes(owner).join()).isEqualTo(2);
		assertThat(repository.homes(UUID.randomUUID()).join()).isEmpty();

		assertThat(repository.deleteHome(owner, "mine").join()).isTrue();
		assertThat(repository.deleteHome(owner, "mine").join()).isFalse();
		repository.clearHomes(owner).join();
		assertThat(repository.countHomes(owner).join()).isZero();
	}

	@Test
	void warpsAreUpsertedById() {
		repository.saveWarp(new Warp("spawn", "world", 1.0, 64.0, 2.0, 0.0F, 0.0F, ""), "admin").join();
		repository.saveWarp(new Warp("spawn", "world_nether", 5.0, 70.0, 6.0, 90.0F, 10.0F, "vip.warp"), "owner")
				.join();
		repository.saveWarp(new Warp("shop", "world", 3.0, 65.0, 4.0, 0.0F, 0.0F, ""), "admin").join();

		List<Warp> warps = repository.warps().join();
		assertThat(warps).extracting(Warp::name).containsExactly("shop", "spawn");
		Warp spawn = repository.warp("spawn").join().orElseThrow();
		assertThat(spawn.world()).isEqualTo("world_nether");
		assertThat(spawn.permission()).isEqualTo("vip.warp");
		assertThat(spawn.yaw()).isEqualTo(90.0F);

		assertThat(repository.deleteWarp("spawn").join()).isTrue();
		assertThat(repository.deleteWarp("spawn").join()).isFalse();
		assertThat(repository.warp("spawn").join()).isEmpty();
	}

	@Test
	void spawnsAreUpsertedAndFallBackToThePrimaryWorld() {
		repository.saveSpawn(new SpawnPoint("world", 1.0, 64.0, 2.0, 0.0F, 0.0F), "admin").join();
		repository.saveSpawn(new SpawnPoint("world", 3.0, 65.0, 4.0, 90.0F, 0.0F), "owner").join();

		SpawnPoint world = repository.spawn("world").join().orElseThrow();
		assertThat(world.x()).isEqualTo(3.0);
		assertThat(world.yaw()).isEqualTo(90.0F);
		assertThat(repository.spawnFor("world_nether", "world").join()).contains(world);
		assertThat(repository.spawnFor("world_the_end", null).join()).isEmpty();
		assertThat(repository.spawn("missing").join()).isEmpty();
	}

	private static Home home(UUID owner, String name, double x) {
		return new Home(owner, name, "world", x, 64.0, x, 0.0F, 0.0F);
	}
}
