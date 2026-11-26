package com.example.fpvfleet.controller;

import com.example.fpvfleet.dto.PilotFlightStatsDto;
import com.example.fpvfleet.dto.ScheduledJobDto;
import com.example.fpvfleet.service.FlightStatsService;
import com.example.fpvfleet.service.SchedulerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class SchedulingControllersTest {

    @Mock
    private FlightStatsService flightStatsService;

    @Mock
    private SchedulerService schedulerService;

    @Test
    void getPilotStats_returnsOkWithServiceResult() {
        List<PilotFlightStatsDto> stats = List.of(new PilotFlightStatsDto(1L, "ace", 30, null, null, 1, 10L, null));
        given(flightStatsService.getAllStats()).willReturn(stats);

        ResponseEntity<List<PilotFlightStatsDto>> response = new StatsController(flightStatsService).getPilotStats();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(stats);
    }

    @Test
    void listJobs_returnsOkWithServiceResult() {
        List<ScheduledJobDto> jobs = List.of(new ScheduledJobDto("j", "g", "C", true, Map.of(), List.of()));
        given(schedulerService.listJobs()).willReturn(jobs);

        ResponseEntity<List<ScheduledJobDto>> response = new SchedulerController(schedulerService).listJobs();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isSameAs(jobs);
    }

    @Test
    void runNow_returnsAcceptedAndDelegates() {
        Map<String, Object> overrides = Map.of("periodDays", 7);

        ResponseEntity<Void> response = new SchedulerController(schedulerService)
                .runNow("fleet-reporting", "flight-stats", overrides);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        then(schedulerService).should().runNow("fleet-reporting", "flight-stats", overrides);
    }
}
