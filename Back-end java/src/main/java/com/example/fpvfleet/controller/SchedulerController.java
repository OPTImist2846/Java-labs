package com.example.fpvfleet.controller;

import com.example.fpvfleet.dto.ScheduledJobDto;
import com.example.fpvfleet.service.SchedulerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/scheduler/jobs")
@RequiredArgsConstructor
public class SchedulerController {

    private final SchedulerService schedulerService;

    @GetMapping
    public ResponseEntity<List<ScheduledJobDto>> listJobs() {
        return ResponseEntity.ok(schedulerService.listJobs());
    }

    @PostMapping("/{group}/{name}/run")
    public ResponseEntity<Void> runNow(@PathVariable String group, @PathVariable String name,
                                       @RequestBody(required = false) Map<String, Object> overrides) {
        schedulerService.runNow(group, name, overrides);
        return ResponseEntity.accepted().build();
    }
}
