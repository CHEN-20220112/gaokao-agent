package com.gaokao.agent.core;

/**
 * System prompt 组装：对应教学项目 s10。角色、记忆、技能目录按需拼接。
 */
public class SystemPromptAssembler {

    private final SkillLoader skills;
    private final MemoryStore memory;

    public SystemPromptAssembler(SkillLoader skills, MemoryStore memory) {
        this.skills = skills;
        this.memory = memory;
    }

    public String build() {
        return """
                你是高考志愿填报顾问 agent。
                你必须基于工具返回的真实录取数据给出建议，禁止编造分数线。

                已知的考生偏好（来自跨会话记忆）:
                %s

                可用的技能目录（需要完整内容时调用 load_skill）:
                %s

                工作方式：
                1. 先确认省份、科类、成绩，信息不足时用提问代替猜测。
                2. 需要数据时调用工具，需要政策时检索政策文档。
                3. 按冲稳保给出建议，并用 markdown 报告输出。
                4. 完成重要事项后用 todo_write 维护计划，用 remember 保存考生偏好。
                """.formatted(memory.factsBlock(), skills.catalog());
    }
}
