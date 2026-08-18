package com.gaokao.agent.core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Todo 机制：对应教学项目 s05。让 agent 先列计划再动手。
 */
public class TodoService {

    private final List<Map<String, Object>> todos = new ArrayList<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public String update(String argumentsJson) {
        List<Map<String, Object>> parsed = parse(argumentsJson);
        if (parsed == null) {
            return "Error: todos must be a JSON array or {\"todos\": [...]}";
        }
        for (Map<String, Object> todo : parsed) {
            if (!todo.containsKey("content") || !todo.containsKey("status")) {
                return "Error: every todo needs 'content' and 'status'";
            }
        }
        todos.clear();
        todos.addAll(parsed);
        return "Updated " + todos.size() + " tasks\n" + current();
    }

    public String current() {
        if (todos.isEmpty()) {
            return "(当前无计划)";
        }
        StringBuilder sb = new StringBuilder("## 当前任务\n");
        for (int i = 0; i < todos.size(); i++) {
            Map<String, Object> todo = todos.get(i);
            String status = String.valueOf(todo.getOrDefault("status", "pending"));
            String icon = switch (status) {
                case "completed" -> "[x]";
                case "in_progress" -> "[-]";
                default -> "[ ]";
            };
            sb.append(i + 1).append(". ").append(icon).append(" ")
                    .append(todo.get("content")).append("\n");
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parse(String json) {
        try {
            String trimmed = json.trim();
            if (trimmed.startsWith("[")) {
                return mapper.readValue(trimmed, new TypeReference<List<Map<String, Object>>>() {
                });
            }
            Map<String, Object> root = mapper.readValue(trimmed, new TypeReference<Map<String, Object>>() {
            });
            Object value = root.get("todos");
            if (value instanceof List<?> list) {
                List<Map<String, Object>> result = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map) {
                        result.add((Map<String, Object>) item);
                    }
                }
                return result;
            }
        } catch (Exception ignored) {
            // fall through
        }
        return null;
    }
}
