package com.gaokao.agent.core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 跨会话记忆：对应教学项目 s09。文件持久化，重启后仍然生效。
 */
public class MemoryStore {

    private final Path file;
    private final Map<String, String> facts = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public MemoryStore(Path file) {
        this.file = file;
        load();
    }

    public synchronized String remember(String key, String value) {
        facts.put(key, value);
        save();
        return "已记住: " + key + " = " + value;
    }

    public synchronized String factsBlock() {
        if (facts.isEmpty()) {
            return "(暂无已保存的考生偏好)";
        }
        StringBuilder sb = new StringBuilder();
        facts.forEach((key, value) -> sb.append("- ").append(key).append(": ").append(value).append("\n"));
        return sb.toString().strip();
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            Map<String, String> loaded = mapper.readValue(text, new TypeReference<Map<String, String>>() {
            });
            facts.putAll(loaded);
        } catch (IOException ignored) {
            // corrupt file starts empty
        }
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(facts),
                    StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // memory persistence is best effort
        }
    }
}
