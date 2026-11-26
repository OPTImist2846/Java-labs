package com.example.fpvfleet.exception;

import com.example.fpvfleet.common.api.ErrorResponse;
import com.example.fpvfleet.maintenance.DroneNotAirworthyException;
import com.example.fpvfleet.maintenance.MaintenanceDataNotFoundException;
import com.example.fpvfleet.maintenance.MaintenanceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("GET", "/api/v1/drones/99");
    }

    @Test
    void handleNotFound_resourceMissing_returns404WithMessageAndPath() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Дрон з ID 99 не знайдено");

        ResponseEntity<ErrorResponse> response = handler.handleNotFound(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getStatus()).isEqualTo(404);
        assertThat(response.getBody().getMessage()).isEqualTo("Дрон з ID 99 не знайдено");
        assertThat(response.getBody().getPath()).isEqualTo("/api/v1/drones/99");
        assertThat(response.getBody().getTimestamp()).isNotNull();
    }

    @Test
    void handleMaintenanceNotFound_returns404() {
        ResponseEntity<ErrorResponse> response = handler.handleMaintenanceNotFound(
                new MaintenanceDataNotFoundException(7L), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getMessage()).contains("7");
    }

    @Test
    void handleMaintenanceUnavailable_returns503WithReason() {
        ResponseEntity<ErrorResponse> response = handler.handleMaintenanceUnavailable(
                new MaintenanceUnavailableException("Сервіс обслуговування недоступний по HTTP", new RuntimeException()), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().getStatus()).isEqualTo(503);
        assertThat(response.getBody().getMessage()).contains("недоступний");
    }

    @Test
    void handleNotAirworthy_returns409() {
        ResponseEntity<ErrorResponse> response = handler.handleNotAirworthy(
                new DroneNotAirworthyException(7L, "Потрібне технічне обслуговування"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getMessage()).contains("Потрібне технічне обслуговування");
    }

    @Test
    void handleBadRequest_illegalArgument_returns400WithOriginalMessage() {
        ResponseEntity<ErrorResponse> response = handler.handleBadRequest(new IllegalArgumentException("pilotId є обов'язковим"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().getError()).isEqualTo("Bad Request");
        assertThat(response.getBody().getMessage()).isEqualTo("pilotId є обов'язковим");
    }

    @Test
    void handleConflict_dataIntegrityViolation_returns409WithoutLeakingSqlDetails() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("Duplicate entry 'ace' for key 'username'");

        ResponseEntity<ErrorResponse> response = handler.handleConflict(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().getMessage()).doesNotContain("Duplicate entry");
    }

    @Test
    void handleAccessDenied_deniedByPreAuthorize_returns403() {
        ResponseEntity<ErrorResponse> response = handler.handleAccessDenied(new AccessDeniedException("Access Denied"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getMessage()).contains("Access Denied");
    }

    @Test
    void handleGlobalException_unexpectedError_returns500WithGenericMessage() {
        ResponseEntity<ErrorResponse> response = handler.handleGlobalException(new IllegalStateException("NPE in internals"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getMessage()).doesNotContain("NPE");
    }

    @Test
    void handleRateLimit_limitExceeded_returns429WithRetryAfterHeader() {
        ResponseEntity<ErrorResponse> response = handler.handleRateLimit(new RateLimitExceededException(17), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("17");
        assertThat(response.getBody().getStatus()).isEqualTo(429);
        assertThat(response.getBody().getMessage()).contains("17");
    }
}
