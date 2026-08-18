package com.gaokao.agent.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 后台任务：对应教学项目 s13。慢操作放后台执行，主循环继续响应。
 */
public class BackgroundService {

    private final Map<String, String> statuses = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newCachedThreadPool();

    public String submit(String name, Runnable work) {
        String id = "bg_" + System.currentTimeMillis();
        statuses.put(id, "running: " + name);
        pool.submit(() -> {
            try {
                work.run();
                statuses.put(id, "done: " + name);
            } catch (Exception e) {
                statuses.put(id, "error: " + name + " -> " + e.getMessage());
            }
        });
        return "已提交后台任务 " + id + " (" + name + ")";
    }

    public String status(String id) {
        return statuses.getOrDefault(id, "任务不存在: " + id);
    }
}
