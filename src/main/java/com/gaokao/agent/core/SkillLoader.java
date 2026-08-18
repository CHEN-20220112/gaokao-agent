package com.gaokao.agent.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Skill 两级加载：对应教学项目 s07。
 * 启动时只把 name + description 目录注入 system prompt；完整内容由 load_skill 工具按需取回。
 */
public class SkillLoader {

    public record Skill(String name, String description, String content) {
    }

    private final Map<String, Skill> skills = new LinkedHashMap<>();

    public SkillLoader(Path skillsDir) {
        scan(skillsDir);
    }

    private void scan(Path skillsDir) {
        if (!Files.isDirectory(skillsDir)) {
            return;
        }
        try (Stream<Path> dirs = Files.list(skillsDir)) {
            dirs.filter(Files::isDirectory)
                    .sorted()
                    .forEach(dir -> {
                        Path manifest = dir.resolve("SKILL.md");
                        if (Files.exists(manifest)) {
                            try {
                                String raw = Files.readString(manifest, StandardCharsets.UTF_8);
                                Skill skill = parse(dir.getFileName().toString(), raw);
                                skills.put(skill.name(), skill);
                            } catch (IOException ignored) {
                                // skip unreadable skill
                            }
                        }
                    });
        } catch (IOException ignored) {
            // no skills
        }
    }

    private Skill parse(String fallbackName, String raw) {
        String name = fallbackName;
        String description = firstHeading(raw);
        String content = raw;
        if (raw.startsWith("---")) {
            String[] parts = raw.split("---", 3);
            if (parts.length == 3) {
                String frontmatter = parts[1];
                content = parts[2].strip();
                for (String line : frontmatter.split("\n")) {
                    if (line.startsWith("name:")) {
                        name = line.substring(5).trim();
                    } else if (line.startsWith("description:")) {
                        description = line.substring(12).trim();
                    }
                }
            }
        }
        return new Skill(name, description, content);
    }

    private String firstHeading(String raw) {
        for (String line : raw.split("\n")) {
            if (line.startsWith("#")) {
                return line.replaceFirst("^#+\\s*", "");
            }
        }
        return raw.substring(0, Math.min(60, raw.length()));
    }

    public String catalog() {
        if (skills.isEmpty()) {
            return "(无可用技能)";
        }
        StringBuilder sb = new StringBuilder();
        for (Skill skill : skills.values()) {
            sb.append("- **").append(skill.name()).append("**: ")
                    .append(skill.description()).append("\n");
        }
        return sb.toString().strip();
    }

    public String load(String name) {
        Skill skill = skills.get(name);
        return skill == null ? "Skill not found: " + name : skill.content();
    }
}
