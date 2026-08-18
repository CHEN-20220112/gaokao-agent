package com.gaokao.agent.domain;

public record AdmissionRecord(
        int year,
        String province,
        String category,
        String batch,
        String university,
        String major,
        int minScore,
        Integer minRank,
        String note) {
}
