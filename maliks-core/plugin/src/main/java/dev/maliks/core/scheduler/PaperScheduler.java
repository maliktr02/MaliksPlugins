package dev.maliks.core.scheduler;

import dev.maliks.api.MaliksScheduler;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Paper bölge zamanlayıcıları üzerinden çalışan uygulama.
 *
 * <p>
 * Paper'da global bölge zamanlayıcısı ana iş parçacığına delege edilir;
 * Folia'da gerçek bölge zamanlayıcısı kullanılır. Böylece aynı kod iki
 * platformda da geçerlidir.
 */
public final class PaperScheduler implements MaliksScheduler {

	private static final String FOLIA_MARKER = "io.papermc.paper.threadedregions.RegionizedServer";

	private final Plugin plugin;
	private final boolean folia;

	public PaperScheduler(Plugin plugin) {
		this.plugin = plugin;
		this.folia = classPresent(FOLIA_MARKER);
	}

	@Override
	public MaliksTask runSync(Runnable task) {
		return wrap(Bukkit.getGlobalRegionScheduler().run(plugin, ignored -> task.run()));
	}

	@Override
	public MaliksTask runSyncLater(Runnable task, long delayTicks) {
		return wrap(
				Bukkit.getGlobalRegionScheduler().runDelayed(plugin, ignored -> task.run(), Math.max(1, delayTicks)));
	}

	@Override
	public MaliksTask runSyncTimer(Runnable task, long delayTicks, long periodTicks) {
		return wrap(Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, ignored -> task.run(),
				Math.max(1, delayTicks), Math.max(1, periodTicks)));
	}

	@Override
	public MaliksTask runAsync(Runnable task) {
		return wrap(Bukkit.getAsyncScheduler().runNow(plugin, ignored -> task.run()));
	}

	@Override
	public MaliksTask runAsyncLater(Runnable task, long delay, TimeUnit unit) {
		return wrap(Bukkit.getAsyncScheduler().runDelayed(plugin, ignored -> task.run(), Math.max(1, delay), unit));
	}

	@Override
	public MaliksTask runAsyncTimer(Runnable task, long delay, long period, TimeUnit unit) {
		return wrap(Bukkit.getAsyncScheduler().runAtFixedRate(plugin, ignored -> task.run(), Math.max(1, delay),
				Math.max(1, period), unit));
	}

	@Override
	public boolean isFolia() {
		return folia;
	}

	private static MaliksTask wrap(io.papermc.paper.threadedregions.scheduler.ScheduledTask task) {
		return new MaliksTask() {
			@Override
			public void cancel() {
				task.cancel();
			}

			@Override
			public boolean isCancelled() {
				return task.isCancelled();
			}
		};
	}

	private static boolean classPresent(String className) {
		try {
			Class.forName(className, false, PaperScheduler.class.getClassLoader());
			return true;
		} catch (ClassNotFoundException ignored) {
			return false;
		}
	}
}
