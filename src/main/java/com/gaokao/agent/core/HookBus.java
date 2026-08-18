package com.gaokao.agent.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Hook 总线：对应教学项目 s04 的 hooks 机制。
 * 事件挂在 agent loop 前后，不修改主循环即可扩展行为。
 */
public class HookBus {

    public enum Event {
        USER_PROMPT_SUBMIT,
        PRE_TOOL_USE,
        POST_TOOL_USE,
        STOP
    }

    @FunctionalInterface
    public interface Hook {
        void on(Event event, Object... args);
    }

    private final Map<Event, List<Hook>> hooks = new EnumMap<>(Event.class);

    public HookBus() {
        for (Event event : Event.values()) {
            hooks.put(event, new ArrayList<>());
        }
    }

    public void register(Event event, Hook hook) {
        hooks.get(event).add(hook);
    }

    public void trigger(Event event, Object... args) {
        for (Hook hook : hooks.get(event)) {
            try {
                hook.on(event, args);
            } catch (Exception e) {
                System.err.println("[hook error] " + event + ": " + e.getMessage());
            }
        }
    }

    public static HookBus withConsoleLogging() {
        HookBus bus = new HookBus();
        bus.register(Event.USER_PROMPT_SUBMIT, (event, args) ->
                System.out.println("[hook] UserPromptSubmit"));
        bus.register(Event.PRE_TOOL_USE, (event, args) -> {
            if (args.length > 0) {
                System.out.println("[hook] PreToolUse: " + args[0]);
            }
        });
        bus.register(Event.POST_TOOL_USE, (event, args) -> {
            if (args.length > 1) {
                String output = String.valueOf(args[1]);
                System.out.println("[hook] PostToolUse: " + output.substring(0, Math.min(80, output.length())).replace('\n', ' '));
            }
        });
        bus.register(Event.STOP, (event, args) ->
                System.out.println("[hook] Stop"));
        return bus;
    }
}
