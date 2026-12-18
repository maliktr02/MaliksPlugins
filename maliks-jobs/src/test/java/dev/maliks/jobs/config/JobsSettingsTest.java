package dev.maliks.jobs.config;

import static org.assertj.core.api.Assertions.assertThat;

import dev.maliks.jobs.config.JobsSettings.Job;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class JobsSettingsTest {

	private static YamlConfiguration miner() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("jobs.miner.display", "<aqua>Miner</aqua>");
		config.set("jobs.miner.icon", "diamond_pickaxe");
		config.set("jobs.miner.sources", List.of(Map.of("counter", "block.*", "xp", 2, "money", 0.5),
				Map.of("counter", "block.DIAMOND_ORE", "xp", 20, "money", 5.0)));
		config.set("jobs.miner.bonus-permissions.10", List.of("essentials.heal"));
		config.set("jobs.miner.bonus-permissions.two", List.of("ignored"));
		return config;
	}

	@Test
	void emptyConfigYieldsNoJobs() {
		JobsSettings settings = JobsSettings.load(new YamlConfiguration());

		assertThat(settings.jobs()).isEmpty();
		assertThat(settings.flushSeconds()).isEqualTo(30);
		assertThat(settings.mirrorPrefix()).isEqualTo("jobs-xp.");
	}

	@Test
	void jobsAreParsedWithCurveDefaults() {
		Job job = JobsSettings.load(miner()).job("MINER").orElseThrow();

		assertThat(job.id()).isEqualTo("miner");
		assertThat(job.icon()).isEqualTo("DIAMOND_PICKAXE");
		assertThat(job.permission()).isEmpty();
		assertThat(job.sources()).hasSize(2);
		assertThat(job.xpToNext(0)).isEqualTo(100);
		assertThat(job.atMax(49)).isFalse();
		assertThat(job.atMax(50)).isTrue();
		assertThat(job.bonusPermissions()).containsOnlyKeys(10);
	}

	@Test
	void exactCountersBeatWildcards() {
		Job job = JobsSettings.load(miner()).job("miner").orElseThrow();

		assertThat(job.sourceFor("block.DIAMOND_ORE").xp()).isEqualTo(20);
		assertThat(job.sourceFor("block.STONE").xp()).isEqualTo(2);
		assertThat(job.sourceFor("kill.ZOMBIE")).isNull();
	}

	@Test
	void perJobCurveOverridesTheDefault() {
		YamlConfiguration config = miner();
		config.set("jobs.miner.base-xp", 50);
		config.set("jobs.miner.growth-xp", 10);
		config.set("jobs.miner.max-level", 5);

		Job job = JobsSettings.load(config).job("miner").orElseThrow();

		assertThat(job.xpToNext(3)).isEqualTo(80);
		assertThat(job.atMax(5)).isTrue();
	}

	@Test
	void malformedJobsAreSkipped() {
		YamlConfiguration config = miner();
		config.set("jobs.bad name", "not a section");
		config.set("jobs.no-sources.display", "Nothing");
		config.set("jobs.zero-xp.sources", List.of(Map.of("counter", "block.*", "xp", 0)));

		assertThat(JobsSettings.load(config).jobs()).containsOnlyKeys("miner");
	}

	@Test
	void flushSecondsAreClamped() {
		YamlConfiguration config = new YamlConfiguration();
		config.set("flush-seconds", 1);

		assertThat(JobsSettings.load(config).flushSeconds()).isEqualTo(5);
	}

	@Test
	void levelUnlocksCumulativeBonuses() {
		YamlConfiguration config = miner();
		config.set("jobs.miner.bonus-permissions.3", List.of("essentials.feed"));
		Job job = JobsSettings.load(config).job("miner").orElseThrow();

		assertThat(job.permissionsAt(2)).isEmpty();
		assertThat(job.permissionsAt(3)).containsExactly("essentials.feed");
		assertThat(job.permissionsAt(12)).containsExactly("essentials.feed", "essentials.heal");
	}
}
