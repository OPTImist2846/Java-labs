package com.example.fpvfleet.common.api;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseTest {

    @Test
    void of_fillsAllFields() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 26, 20, 0);

        ErrorResponse response = ErrorResponse.of(404, "Not Found", "Дрона не знайдено", "/api/v1/drones/9", now);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getError()).isEqualTo("Not Found");
        assertThat(response.getMessage()).isEqualTo("Дрона не знайдено");
        assertThat(response.getPath()).isEqualTo("/api/v1/drones/9");
        assertThat(response.getTimestamp()).isEqualTo(now);
    }
}
