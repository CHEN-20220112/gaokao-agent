package com.gaokao.agent.core;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 定时调度：对应教学项目 s14。支持 "every Nm" 和 "daily HH:mm" 两种规格，
 * 到点后把提醒文案放入待处理队列，由 CLI 在下一次交互时取出。
 */
public class CronScheduler {

    public record CronJob(String id, String spec, String prompt) {
    }

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "gaokao-cron");
        thread.setDaemon(true);
        return thread;
    });
    private final BlockingQueue<String> pending = new LinkedBlockingQueue<>();

    public void start(List<CronJob> jobs) {
        for (CronJob job : jobs) {
            schedule(job);
        }
    }

    public String poll() {
        return pending.poll();
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }

    private void schedule(CronJob job) {
        String spec = job.spec().trim();
        if (spec.startsWith("every")) {
            long minutes = parseMinutes(spec);
            scheduler.scheduleAtFixedRate(() -> pending.offer(job.prompt()),
                    minutes, minutes, TimeUnit.MINUTES);
        } else if (spec.startsWith("daily")) {
            String time = spec.substring("daily".length()).trim();
            long initialDelaySeconds = secondsUntil(time);
            scheduler.scheduleAtFixedRate(() -> pending.offer(job.prompt()),
                    initialDelaySeconds, Duration.ofDays(1).toSeconds(), TimeUnit.SECONDS);
        } else {
            System.err.println("[cron] 不支持的调度规格: " + spec);
        }
    }

    private long parseMinutes(String spec) {
        String number = spec.replace("every", "").replace("m", "").replace("min", "").trim();
        return Math.max(1, Long.parseLong(number));
    }

    private long secondsUntil(String hhmm) {
        String[] parts = hhmm.split(":");
        LocalTime target = LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        LocalTime now = LocalTime.now();
        long delta = Duration.between(now, target).getSeconds();
        if (delta <= 0) {
            delta += Duration.ofDays(1).toSeconds();
        }
        return delta;
    }

    public static List<CronJob> parseJobs(String envValue) {
        List<CronJob> jobs = new ArrayList<>();
        if (envValue == null || envValue.isBlank()) {
            return jobs;
        }
        String[] pairs = envValue.split("\\|");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            jobs.add(new CronJob("cron_" + (i / 2 + 1), pairs[i].trim(), pairs[i + 1].trim()));
        }
        return jobs;
    }
}
