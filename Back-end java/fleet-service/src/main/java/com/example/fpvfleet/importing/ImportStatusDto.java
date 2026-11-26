package com.example.fpvfleet.importing;

import java.time.LocalDateTime;
import java.util.List;

public record ImportStatusDto(
        Long id,
        String file,
        String status,
        String exitCode,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        long readCount,
        long writeCount,
        long filterCount,
        long skipCount,
        List<String> failures) {
}
