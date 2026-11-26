package com.example.fpvfleet.service;

import com.example.fpvfleet.repository.AuditEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditRetentionService {

    private final AuditEntryRepository auditEntryRepository;
    private final Clock clock;

    @Transactional
    public int purgeOlderThan(int retentionDays, int batchSize) {
        if (retentionDays < 1) {
            throw new IllegalArgumentException("retentionDays має бути більшим за 0");
        }
        if (batchSize < 1) {
            throw new IllegalArgumentException("batchSize має бути більшим за 0");
        }
        LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(retentionDays);
        int deleted = 0;
        List<Long> ids = auditEntryRepository.findIdsOlderThan(cutoff, PageRequest.of(0, batchSize));
        while (!ids.isEmpty()) {
            auditEntryRepository.deleteAllByIdInBatch(ids);
            deleted += ids.size();
            if (ids.size() < batchSize) {
                break;
            }
            ids = auditEntryRepository.findIdsOlderThan(cutoff, PageRequest.of(0, batchSize));
        }
        log.info("Очищення журналу аудиту: видалено {} записів старших за {}", deleted, cutoff);
        return deleted;
    }
}
