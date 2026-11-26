package com.example.fpvfleet.service;

import com.example.fpvfleet.repository.AuditEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class AuditRetentionServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime CUTOFF_90_DAYS = LocalDateTime.of(2026, 8, 28, 10, 0);

    @Mock
    private AuditEntryRepository repository;

    @Test
    void purgeOlderThan_deletesInBatchesUntilNothingLeft() {
        given(repository.findIdsOlderThan(eq(CUTOFF_90_DAYS), any(Pageable.class)))
                .willReturn(List.of(1L, 2L), List.of(3L));

        int deleted = service().purgeOlderThan(90, 2);

        assertThat(deleted).isEqualTo(3);
        then(repository).should().deleteAllByIdInBatch(List.of(1L, 2L));
        then(repository).should().deleteAllByIdInBatch(List.of(3L));
    }

    @Test
    void purgeOlderThan_secondRunWithSameData_deletesNothing() {
        given(repository.findIdsOlderThan(eq(CUTOFF_90_DAYS), any(Pageable.class)))
                .willReturn(List.of(1L), List.of());

        int first = service().purgeOlderThan(90, 10);
        int second = service().purgeOlderThan(90, 10);

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
    }

    @Test
    void purgeOlderThan_invalidRetention_throwsAndTouchesNothing() {
        assertThatThrownBy(() -> service().purgeOlderThan(0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("retentionDays");
        then(repository).should(never()).deleteAllByIdInBatch(any());
    }

    @Test
    void purgeOlderThan_invalidBatchSize_throws() {
        assertThatThrownBy(() -> service().purgeOlderThan(30, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("batchSize");
    }

    private AuditRetentionService service() {
        return new AuditRetentionService(repository, CLOCK);
    }
}
