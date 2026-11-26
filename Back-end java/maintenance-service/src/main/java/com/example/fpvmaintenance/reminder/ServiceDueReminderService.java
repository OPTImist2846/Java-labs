package com.example.fpvmaintenance.reminder;

import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceDueReminderService {

    public static final String TASK_NAME = "service-due-reminder";

    private final MaintenanceService maintenanceService;
    private final ScheduledTaskRunRepository runRepository;
    private final ReminderProperties properties;
    private final Clock clock;

    @Transactional
    public ScheduledTaskRun remindAboutServiceDue() {
        List<MaintenanceStatusDto> due = maintenanceService.findServiceDue();
        due.forEach(drone -> log.info("НАГАДУВАННЯ: дрону {} '{}' потрібне ТО, наліт з моменту обслуговування {} хв",
                drone.droneId(), drone.droneName(), drone.minutesSinceService()));
        ScheduledTaskRun run = runRepository.save(ScheduledTaskRun.builder()
                .taskName(TASK_NAME)
                .instanceId(properties.instanceId())
                .startedAt(LocalDateTime.now(clock))
                .dueDrones(due.size())
                .build());
        log.info("Завдання {} виконав інстанс {}: дронів на ТО {}", TASK_NAME, properties.instanceId(), due.size());
        return run;
    }

    @Transactional(readOnly = true)
    public List<ScheduledTaskRun> recentRuns(int limit) {
        if (limit < 1 || limit > 200) {
            throw new IllegalArgumentException("limit має бути в межах 1..200");
        }
        return runRepository.findAllByOrderByIdDesc(PageRequest.of(0, limit));
    }
}
