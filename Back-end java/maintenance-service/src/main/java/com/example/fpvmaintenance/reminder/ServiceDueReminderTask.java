package com.example.fpvmaintenance.reminder;

import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ServiceDueReminderTask {

    private final ServiceDueReminderService reminderService;

    @Scheduled(cron = "${maintenance.reminder.cron}", zone = "${maintenance.reminder.zone}")
    @SchedulerLock(name = ServiceDueReminderService.TASK_NAME,
            lockAtMostFor = "${maintenance.reminder.lock-at-most-for}",
            lockAtLeastFor = "${maintenance.reminder.lock-at-least-for}")
    public void remind() {
        reminderService.remindAboutServiceDue();
    }
}
