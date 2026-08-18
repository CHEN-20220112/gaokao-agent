package com.gaokao.agent.cli;

import com.gaokao.agent.config.AppConfig;
import com.gaokao.agent.domain.AdmissionRepository;
import com.gaokao.agent.domain.RecommendationEngine;
import com.gaokao.agent.rag.KeywordRagService;
import com.gaokao.agent.rag.RagService;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 无需 API Key 的演示模式：规则引擎 + 关键词检索，方便先跑通流程。
 */
public class StubCli {

    private static final Pattern SCORE = Pattern.compile("(\\d{3})");
    private static final List<String> PROVINCES = List.of("四川", "广东", "山东", "河南", "湖北", "江苏", "浙江");

    private final AppConfig config;

    public StubCli(AppConfig config) {
        this.config = config;
    }

    public void run() {
        RecommendationEngine engine = buildEngine();
        RagService rag = buildRag();

        System.out.println("高考志愿填报 agent（stub 模式：规则引擎 + 关键词检索，未调用 LLM）");
        System.out.println("示例输入: 成绩 630 物理类 四川  或  历史类 570");
        System.out.println("输入 q 退出。\n");

        Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
        while (true) {
            System.out.print("gaokao(stub) >> ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String line = scanner.nextLine().trim();
            if (line.isBlank()) {
                continue;
            }
            if (line.equalsIgnoreCase("q") || line.equalsIgnoreCase("exit")) {
                break;
            }
            if (line.equalsIgnoreCase("help")) {
                System.out.println("用法: 成绩 <分数> [物理类|历史类] [省份]\n");
                continue;
            }

            handle(line, engine, rag);
        }
    }

    public void runDemo() {
        RecommendationEngine engine = buildEngine();
        RagService rag = buildRag();
        System.out.println("=== 高考志愿填报 agent 演示（stub 模式） ===\n");
        handle("成绩 630 物理类 四川", engine, rag);
        handle("历史类 570 四川", engine, rag);
    }

    private void handle(String line, RecommendationEngine engine, RagService rag) {
        Matcher matcher = SCORE.matcher(line);
        if (!matcher.find()) {
            System.out.println("未识别到成绩，示例: 成绩 630 物理类 四川\n");
            return;
        }
        int score = Integer.parseInt(matcher.group(1));
        String category = line.contains("历史") ? "历史类" : "物理类";
        String province = PROVINCES.stream().filter(line::contains).findFirst().orElse("四川");

        System.out.println("\n" + engine.toMarkdown(score, province, category));
        System.out.println("### 相关政策摘要（关键词检索）\n");
        System.out.println(rag.search(category.contains("历史") ? "调剂 退档" : "平行志愿 冲稳保", 2));
        System.out.println();
    }

    private RecommendationEngine buildEngine() {
        AdmissionRepository repository =
                new AdmissionRepository(config.dataDir().resolve("admissions.csv"));
        return new RecommendationEngine(repository);
    }

    private RagService buildRag() {
        return new KeywordRagService(config.dataDir().resolve("policies"));
    }
}
