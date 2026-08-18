package com.gaokao.agent.domain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 结构化录取数据仓库：从 CSV 加载，按省份/科类查询。
 * 真实项目中可替换为数据库，但工具接口保持不变。
 */
public class AdmissionRepository {

    private final Path csvPath;
    private List<AdmissionRecord> records;

    public AdmissionRepository(Path csvPath) {
        this.csvPath = csvPath;
    }

    public List<AdmissionRecord> query(String province, String category) {
        return all().stream()
                .filter(r -> r.province().equals(province))
                .filter(r -> r.category().equals(category))
                .sorted(Comparator.comparing(AdmissionRecord::university)
                        .thenComparing(AdmissionRecord::major)
                        .thenComparing(AdmissionRecord::year).reversed())
                .toList();
    }

    public List<AdmissionRecord> all() {
        if (records == null) {
            records = load();
        }
        return records;
    }

    private List<AdmissionRecord> load() {
        List<AdmissionRecord> result = new ArrayList<>();
        try {
            List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line.isBlank() || line.startsWith("year,")) {
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length < 8) {
                    continue;
                }
                String rank = parts[7].trim();
                Integer minRank = rank.isEmpty() ? null : Integer.valueOf(rank);
                result.add(new AdmissionRecord(
                        Integer.parseInt(parts[0].trim()),
                        parts[1].trim(),
                        parts[2].trim(),
                        parts[3].trim(),
                        parts[4].trim(),
                        parts[5].trim(),
                        Integer.parseInt(parts[6].trim()),
                        minRank,
                        parts.length > 8 ? parts[8].trim() : ""));
            }
        } catch (IOException e) {
            throw new IllegalStateException("无法读取录取数据: " + csvPath, e);
        }
        return result;
    }
}
