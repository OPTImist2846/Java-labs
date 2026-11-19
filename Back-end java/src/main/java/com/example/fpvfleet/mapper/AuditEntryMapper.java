package com.example.fpvfleet.mapper;

import com.example.fpvfleet.dto.AuditEntryDto;
import com.example.fpvfleet.entity.AuditEntry;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AuditEntryMapper {

    AuditEntryDto toDto(AuditEntry auditEntry);
}
