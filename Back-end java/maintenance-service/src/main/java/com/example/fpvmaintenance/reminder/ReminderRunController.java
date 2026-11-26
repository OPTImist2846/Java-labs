package com.example.fpvmaintenance.reminder;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/maintenance/reminder-runs")
@RequiredArgsConstructor
public class ReminderRunController {

    private final ServiceDueReminderService reminderService;

    @GetMapping
    public ResponseEntity<List<ScheduledTaskRun>> recentRuns(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(reminderService.recentRuns(limit));
    }
}
