package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.AuditEntryDto;
import com.example.fpvfleet.entity.AuditEntry;
import com.example.fpvfleet.mapper.AuditEntryMapper;
import com.example.fpvfleet.repository.AuditEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditEntryRepository auditEntryRepository;

    @Spy
    private AuditEntryMapper auditEntryMapper = Mappers.getMapper(AuditEntryMapper.class);

    @InjectMocks
    private AuditService auditService;

    @Captor
    private ArgumentCaptor<Pageable> pageableCaptor;

    @Test
    void getRecentEntries_validLimit_requestsNewestFirstPageAndMapsEntries() {
        AuditEntry entry = AuditEntry.builder().id(1L).occurredAt(LocalDateTime.of(2026, 11, 19, 10, 0))
                .username("admin").action("CREATE").resourceType("Pilot").resourceId(7L).outcome("SUCCESS").build();
        given(auditEntryRepository.findAll(any(Pageable.class))).willReturn(new PageImpl<>(List.of(entry)));

        List<AuditEntryDto> result = auditService.getRecentEntries(20);

        then(auditEntryRepository).should().findAll(pageableCaptor.capture());
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort().getOrderFor("occurredAt").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(result).singleElement().satisfies(dto -> {
            assertThat(dto.getUsername()).isEqualTo("admin");
            assertThat(dto.getResourceId()).isEqualTo(7L);
            assertThat(dto.getOutcome()).isEqualTo("SUCCESS");
        });
    }

    @Test
    void getRecentEntries_maxLimit_isAccepted() {
        given(auditEntryRepository.findAll(any(Pageable.class))).willReturn(new PageImpl<>(List.of()));

        List<AuditEntryDto> result = auditService.getRecentEntries(AuditService.MAX_LIMIT);

        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 201})
    void getRecentEntries_limitOutOfRange_throwsIllegalArgument(int limit) {
        assertThatThrownBy(() -> auditService.getRecentEntries(limit))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
    }
}
