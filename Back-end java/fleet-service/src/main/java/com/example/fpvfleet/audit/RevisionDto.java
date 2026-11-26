package com.example.fpvfleet.audit;

import java.time.Instant;
import java.util.Map;

public record RevisionDto(
        Long revision,
        String type,
        String author,
        Instant changedAt,
        Map<String, Object> snapshot) {
}
