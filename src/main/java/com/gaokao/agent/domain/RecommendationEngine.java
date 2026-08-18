package com.gaokao.agent.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 冲稳保推荐引擎：纯规则逻辑，不依赖 LLM，可在 stub 模式下演示。
 */
public class RecommendationEngine {

    /** 分差低于该值时视为远超历年录取线，不再作为"冲"建议。 */
    private static final int REACH_LIMIT = -3;
    private static final String NOT_RECOMMENDED = "不推荐";

    public record Recommendation(
            String tier,
            String university,
            String major,
            int latestYear,
            int minScore,
            int gap,
            String trend,
            String note) {

        public int tierOrder() {
            return switch (tier) {
                case "冲" -> 0;
                case "稳" -> 1;
                default -> 2;
            };
        }
    }

    private final AdmissionRepository repository;

    public RecommendationEngine(AdmissionRepository repository) {
        this.repository = repository;
    }

    public List<Recommendation> recommend(int score, String province, String category) {
        return allRecommendations(score, province, category).stream()
                .filter(r -> !NOT_RECOMMENDED.equals(r.tier()))
                .toList();
    }

    private List<Recommendation> allRecommendations(int score, String province, String category) {
        List<AdmissionRecord> records = repository.query(province, category);
        Map<String, List<AdmissionRecord>> groups = new LinkedHashMap<>();
        for (AdmissionRecord record : records) {
            groups.computeIfAbsent(record.university() + "|" + record.major(), k -> new ArrayList<>())
                    .add(record);
        }

        List<Recommendation> recommendations = new ArrayList<>();
        for (List<AdmissionRecord> group : groups.values()) {
            List<AdmissionRecord> sorted = group.stream()
                    .sorted(Comparator.comparingInt(AdmissionRecord::year).reversed())
                    .toList();
            AdmissionRecord latest = sorted.get(0);
            int gap = score - latest.minScore();
            String tier = tierOf(gap);
            String trend = trend(sorted);
            String note = riskNote(sorted, score);
            recommendations.add(new Recommendation(
                    tier, latest.university(), latest.major(), latest.year(),
                    latest.minScore(), gap, trend, note));
        }

        Comparator<Recommendation> tierOrder = Comparator.comparing(Recommendation::tierOrder);
        recommendations.sort(tierOrder
                .thenComparing(Recommendation::gap)
                .thenComparing(r -> -r.minScore()));
        return recommendations;
    }

    public String toMarkdown(int score, String province, String category) {
        List<Recommendation> all = recommend(score, province, category);
        long dropped = allRecommendations(score, province, category).stream()
                .filter(r -> NOT_RECOMMENDED.equals(r.tier()))
                .count();
        StringBuilder sb = new StringBuilder();
        sb.append("## 考生信息\n")
                .append("- 省份: ").append(province)
                .append(" / 科类: ").append(category)
                .append(" / 成绩: ").append(score).append("\n\n");
        if (dropped > 0) {
            sb.append("> 另有 ").append(dropped)
                    .append(" 所院校与成绩差距过大（低于历年线 3 分以上），未纳入建议。\n\n");
        }
        for (String tier : List.of("冲", "稳", "保")) {
            List<Recommendation> tierItems = all.stream()
                    .filter(r -> r.tier().equals(tier))
                    .toList();
            if (tierItems.isEmpty()) {
                continue;
            }
            sb.append("### ").append(tier).append("档\n\n");
            sb.append("| 院校 | 专业 | 最近年份 | 最低分 | 分差 | 趋势 | 风险 |\n");
            sb.append("| --- | --- | --- | --- | --- | --- | --- |\n");
            for (Recommendation r : tierItems) {
                sb.append("| ").append(r.university())
                        .append(" | ").append(r.major())
                        .append(" | ").append(r.latestYear())
                        .append(" | ").append(r.minScore())
                        .append(" | ").append(r.gap() >= 0 ? "+" + r.gap() : r.gap())
                        .append(" | ").append(r.trend())
                        .append(" | ").append(r.note())
                        .append(" |\n");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private String tierOf(int gap) {
        if (gap < REACH_LIMIT) {
            return NOT_RECOMMENDED;
        }
        if (gap <= 3) {
            return "冲";
        }
        if (gap <= 15) {
            return "稳";
        }
        return "保";
    }

    private String trend(List<AdmissionRecord> sorted) {
        if (sorted.size() < 2) {
            return "仅一年数据";
        }
        int delta = sorted.get(0).minScore() - sorted.get(1).minScore();
        return delta == 0 ? "与上年持平" : (delta > 0 ? "较上年 +" + delta + " 分" : "较上年 " + delta + " 分");
    }

    private String riskNote(List<AdmissionRecord> sorted, int score) {
        long below = sorted.stream().filter(r -> r.minScore() > score).count();
        if (below > 0) {
            return "近" + sorted.size() + "年有" + below + "年未达线";
        }
        return "近年均达线";
    }
}
