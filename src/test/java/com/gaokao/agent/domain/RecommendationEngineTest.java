package com.gaokao.agent.domain;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecommendationEngineTest {

    private final RecommendationEngine engine = new RecommendationEngine(
            new AdmissionRepository(Path.of("data", "admissions.csv")));

    @Test
    void middleScoreProducesThreeTiers() {
        List<RecommendationEngine.Recommendation> result =
                engine.recommend(630, "四川", "物理类");

        assertFalse(result.isEmpty());
        assertTrue(result.stream().anyMatch(r -> r.tier().equals("冲")));
        assertTrue(result.stream().anyMatch(r -> r.tier().equals("稳")));
        assertTrue(result.stream().anyMatch(r -> r.tier().equals("保")));
        assertEquals("冲", result.get(0).tier());
    }

    @Test
    void veryHighScoreHasNoReachTier() {
        List<RecommendationEngine.Recommendation> result =
                engine.recommend(730, "四川", "物理类");

        assertTrue(result.stream().noneMatch(r -> r.tier().equals("冲")));
        assertTrue(result.stream().allMatch(r -> r.tier().equals("保")));
    }

    @Test
    void farBelowLineSchoolsAreExcluded() {
        List<RecommendationEngine.Recommendation> result =
                engine.recommend(500, "四川", "物理类");

        assertTrue(result.stream().noneMatch(r -> r.university().equals("清华大学")));
        assertTrue(result.stream().noneMatch(r -> r.tier().equals("不推荐")));
        assertTrue(result.stream().allMatch(r -> r.gap() >= -3));
    }

    @Test
    void unknownProvinceReturnsEmpty() {
        assertTrue(engine.recommend(630, "不存在省", "物理类").isEmpty());
    }
}
