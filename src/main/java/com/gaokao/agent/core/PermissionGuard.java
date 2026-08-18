package com.gaokao.agent.core;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

/**
 * 权限治理：对应教学项目 s03。
 * 只读工具放行；写文件工具必须落在 outputs 沙箱目录内；高风险工具需要人工批准。
 */
public class PermissionGuard {

    public enum Decision {
        ALLOW,
        DENY,
        ASK
    }

    public record CheckResult(Decision decision, String reason) {
        public static CheckResult allow() {
            return new CheckResult(Decision.ALLOW, "");
        }
    }

    private final Path outputDir;
    private final boolean autoApprove;
    private final Set<String> alwaysDeny = Set.of("delete_all_data", "shutdown");

    public PermissionGuard(Path outputDir, boolean autoApprove) {
        this.outputDir = outputDir.toAbsolutePath().normalize();
        this.autoApprove = autoApprove;
    }

    public CheckResult check(String toolName, Map<String, Object> args) {
        if (alwaysDeny.contains(toolName)) {
            return new CheckResult(Decision.DENY, "工具被列入拒绝名单");
        }
        if ("save_plan".equals(toolName)) {
            Object fileName = args.get("fileName");
            if (!(fileName instanceof String name) || name.isBlank()) {
                return new CheckResult(Decision.DENY, "缺少 fileName 参数");
            }
            Path target = outputDir.resolve(name).normalize();
            if (!target.startsWith(outputDir)) {
                return new CheckResult(Decision.DENY, "文件路径越出沙箱目录");
            }
            if (autoApprove) {
                return CheckResult.allow();
            }
            return new CheckResult(Decision.ASK, "写入文件 " + target);
        }
        if ("run_background_task".equals(toolName)) {
            return autoApprove
                    ? CheckResult.allow()
                    : new CheckResult(Decision.ASK, "执行后台任务");
        }
        return CheckResult.allow();
    }
}
