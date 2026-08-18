package com.gaokao.agent.core;

@FunctionalInterface
public interface PermissionApprover {
    boolean approve(String toolName, String reason);
}
