package com.gaokao.agent.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MemoryStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void factsSurviveRestart() {
        Path file = tempDir.resolve("memory.json");
        MemoryStore first = new MemoryStore(file);
        first.remember("province", "四川");

        MemoryStore second = new MemoryStore(file);

        assertTrue(second.factsBlock().contains("province: 四川"));
    }
}
