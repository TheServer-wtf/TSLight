package com.mikemik44.light;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Timers that follow the real clock instead of counting ticks, so a second stays a second when the server lags.
 *
 * <p>Everything still runs on the main thread, where the Bukkit API is safe: one small task looks at the clock each tick
 * and starts whatever is due. One instance per plugin is enough.
 */
public class RealTimer {

    /** A running timer; {@link #cancel()} stops it. */
    public static final class Job {
        private final long period;
        private final int catchUp;
        private final Runnable run;
        private long next;
        private boolean done;

        private Job(long next, long period, int catchUp, Runnable run) {
            this.next = next;
            this.period = period;
            this.catchUp = catchUp;
            this.run = run;
        }

        public void cancel() {
            done = true;
        }

        public boolean isDone() {
            return done;
        }
    }

    private static final long MS = 1_000_000L;

    private final Plugin plugin;
    private final List<Job> jobs = new ArrayList<>();

    public RealTimer(Plugin plugin) {
        this.plugin = plugin;
        if (plugin != null) Bukkit.getScheduler().runTaskTimer(plugin, () -> run(System.nanoTime()), 1L, 1L);
    }

    /** Runs every {@code ms} milliseconds. Rounds missed in a lag spike are dropped: for displays and checks. */
    public Job every(long ms, Runnable run) {
        return add(ms, ms, 1, run);
    }

    /** Runs every {@code ms} milliseconds and makes up missed rounds, at most 30 at once: for countdowns. */
    public Job count(long ms, Runnable run) {
        return add(ms, ms, 30, run);
    }

    /** Runs once, {@code ms} milliseconds from now. */
    public Job after(long ms, Runnable run) {
        return add(ms, 0, 1, run);
    }

    private Job add(long delay, long ms, int catchUp, Runnable run) {
        Job job = new Job(now() + Math.max(0, delay) * MS, ms <= 0 ? 0 : ms * MS, catchUp, run);
        jobs.add(job);
        return job;
    }

    long now() {
        return System.nanoTime();
    }

    void run(long now) {
        for (Job job : new ArrayList<>(jobs)) {
            for (int i = 0; i < job.catchUp && !job.done && now - job.next >= 0; i++) {
                if (job.period == 0) job.done = true;
                job.next += job.period;
                try {
                    job.run.run();
                } catch (RuntimeException | LinkageError e) {
                    if (plugin == null) throw e;
                    plugin.getLogger().log(Level.SEVERE, "A timer failed", e);
                }
            }
            if (job.period > 0 && now - job.next >= 0) job.next = now + job.period;
        }
        jobs.removeIf(job -> job.done);
    }
}
