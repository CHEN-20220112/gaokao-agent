package com.gaokao.agent.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PermissionGuardTest {

    @TempDir
    Path tempDir;

    @Test
    void readOnlyToolIsAllowed() {
        PermissionGuard guard = new PermissionGuard(tempDir, false);
        PermissionGuard.CheckResult result = guard.check("query_admissions", Map.of());
        assertEquals(PermissionGuard.Decision.ALLOW, result.decision());
    }

    @Test
    void writeToolInsideSandboxAsksApproval() {
        PermissionGuard guard = new PermissionGuard(tempDir, false);
        PermissionGuard.CheckResult result = guard.check("save_plan", Map.of("fileName", "plan.md"));
        assertEquals(PermissionGuard.Decision.ASK, result.decision());
    }

    @Test
    void pathEscapingSandboxIsDenied() {
        PermissionGuard guard = new PermissionGuard(tempDir, true);
        PermissionGuard.CheckResult result = guard.check("save_plan", Map.of("fileName", "../evil.md"));
        assertEquals(PermissionGuard.Decision.DENY, result.decision());
    }
}
