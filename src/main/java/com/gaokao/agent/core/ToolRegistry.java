package com.gaokao.agent.core;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolSpecification;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工具注册表：name -> (schema, handler)，对应教学项目的 TOOL_HANDLERS dispatch map。
 * 新增工具只需要 register 一次，agent loop 不需要改动。
 */
public class ToolRegistry {

    public record ToolEntry(ToolSpecification specification, ToolHandler handler) {
    }

    private final Map<String, ToolEntry> tools = new LinkedHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public void register(String name, ToolSpecification specification, ToolHandler handler) {
        tools.put(name, new ToolEntry(specification, handler));
    }

    public List<ToolSpecification> specifications() {
        return tools.values().stream().map(ToolEntry::specification).toList();
    }

    public boolean contains(String name) {
        return tools.containsKey(name);
    }

    public String execute(String name, String argumentsJson) throws Exception {
        ToolEntry entry = tools.get(name);
        if (entry == null) {
            return "Unknown tool: " + name;
        }
        return entry.handler().handle(argumentsJson);
    }

    public Map<String, Object> parseArguments(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return Map.of();
        }
        try {
            return mapper.readValue(argumentsJson, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }
}
