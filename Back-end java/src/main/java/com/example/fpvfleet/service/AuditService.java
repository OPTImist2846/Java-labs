package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.AuditEntryDto;
import com.example.fpvfleet.mapper.AuditEntryMapper;
import com.example.fpvfleet.repository.AuditEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    static final int MAX_LIMIT = 200;

    private final AuditEntryRepository auditEntryRepository;
    private final AuditEntryMapper auditEntryMapper;

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditEntryDto> getRecentEntries(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit має бути в межах 1.." + MAX_LIMIT);
        }
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "occurredAt", "id");
        return auditEntryRepository.findAll(PageRequest.of(0, limit, newestFirst)).stream()
                .map(auditEntryMapper::toDto)
                .toList();
    }
}
