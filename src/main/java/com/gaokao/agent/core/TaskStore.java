package com.gaokao.agent.core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 任务系统：对应教学项目 s12。文件持久化、支持依赖与状态流转。
 */
public class TaskStore {

    public record Task(String id, String subject, String description, String status,
                       String owner, List<String> blockedBy) {
    }

    private static final Set<String> VALID_STATUSES =
            Set.of("pending", "in_progress", "completed", "blocked");

    private final Path file;
    private final Map<String, Task> tasks = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public TaskStore(Path file) {
        this.file = file;
        load();
    }

    public synchronized String create(String subject, String description, List<String> blockedBy) {
        if (subject == null || subject.isBlank()) {
            return "Error: subject is required";
        }
        String id = "task_" + System.currentTimeMillis() + "_" + (tasks.size() + 1);
        Task task = new Task(id, subject, description == null ? "" : description,
                "pending", null, blockedBy == null ? List.of() : blockedBy);
        tasks.put(id, task);
        save();
        return "Created " + id + "\n" + list();
    }

    public synchronized String list() {
        if (tasks.isEmpty()) {
            return "(当前无任务)";
        }
        StringBuilder sb = new StringBuilder("## 任务列表\n");
        sb.append("| id | 主题 | 状态 | 负责人 | 依赖 |\n");
        sb.append("| --- | --- | --- | --- | --- |\n");
        for (Task task : tasks.values()) {
            sb.append("| ").append(task.id())
                    .append(" | ").append(task.subject())
                    .append(" | ").append(task.status())
                    .append(" | ").append(task.owner() == null ? "-" : task.owner())
                    .append(" | ").append(String.join(", ", task.blockedBy()))
                    .append(" |\n");
        }
        return sb.toString();
    }

    public synchronized String update(String id, String status, String owner) {
        Task task = tasks.get(id);
        if (task == null) {
            return "Error: task not found: " + id;
        }
        if (!VALID_STATUSES.contains(status)) {
            return "Error: invalid status: " + status + " (pending/in_progress/completed/blocked)";
        }
        Task updated = new Task(id, task.subject(), task.description(), status,
                owner == null || owner.isBlank() ? task.owner() : owner, task.blockedBy());
        tasks.put(id, updated);
        save();
        return "Updated " + id + " -> " + status;
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            Map<String, Task> loaded = mapper.readValue(
                    Files.readString(file, StandardCharsets.UTF_8),
                    new TypeReference<Map<String, Task>>() {
                    });
            tasks.putAll(loaded);
        } catch (IOException ignored) {
            // corrupt file starts empty
        }
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(tasks),
                    StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // persistence is best effort
        }
    }
}
