package com.example.fpvmaintenance.exception;

import com.example.fpvfleet.common.api.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class RestExceptionHandlerTest {

    private final RestExceptionHandler handler = new RestExceptionHandler(
            Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void handleNotFound_returns404WithPath() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        given(request.getRequestURI()).willReturn("/api/v1/maintenance/drones/5");

        ResponseEntity<ErrorResponse> response = handler.handleNotFound(new MaintenanceRecordNotFoundException(5L), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getMessage()).contains("5");
        assertThat(response.getBody().getPath()).isEqualTo("/api/v1/maintenance/drones/5");
    }

    @Test
    void handleConflict_returns409() {
        HttpServletRequest request = mock(HttpServletRequest.class);

        ResponseEntity<ErrorResponse> response = handler.handleConflict(new IllegalStateException("списаний"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getMessage()).isEqualTo("списаний");
    }
}
