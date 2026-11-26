package com.example.fpvfleet.controller;

import com.example.fpvfleet.dto.AuditEntryDto;
import com.example.fpvfleet.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class AuditControllerTest {

    @Mock
    private AuditService auditService;

    @InjectMocks
    private AuditController auditController;

    @Test
    void getRecentEntries_returnsOkWithServiceResult() {
        List<AuditEntryDto> entries = List.of(new AuditEntryDto());
        given(auditService.getRecentEntries(10)).willReturn(entries);

        ResponseEntity<List<AuditEntryDto>> response = auditController.getRecentEntries(10);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(entries);
    }
}
