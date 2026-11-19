package com.example.fpvfleet.controller;

import com.example.fpvfleet.dto.AuditEntryDto;
import com.example.fpvfleet.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    public ResponseEntity<List<AuditEntryDto>> getRecentEntries(@RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(auditService.getRecentEntries(limit));
    }
}
