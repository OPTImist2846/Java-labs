package com.example.fpvfleet.controller;

import com.example.fpvfleet.dto.PilotFlightStatsDto;
import com.example.fpvfleet.service.FlightStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stats")
@RequiredArgsConstructor
public class StatsController {

    private final FlightStatsService flightStatsService;

    @GetMapping("/pilots")
    public ResponseEntity<List<PilotFlightStatsDto>> getPilotStats() {
        return ResponseEntity.ok(flightStatsService.getAllStats());
    }
}
