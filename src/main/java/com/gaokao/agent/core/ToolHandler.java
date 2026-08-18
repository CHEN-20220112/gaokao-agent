package com.gaokao.agent.core;

@FunctionalInterface
public interface ToolHandler {
    String handle(String argumentsJson) throws Exception;
}
