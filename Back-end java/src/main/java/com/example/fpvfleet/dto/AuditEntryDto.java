package com.example.fpvfleet.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AuditEntryDto {
    private Long id;
    private LocalDateTime occurredAt;
    private String username;
    private String action;
    private String resourceType;
    private Long resourceId;
    private String outcome;
    private String details;
}
