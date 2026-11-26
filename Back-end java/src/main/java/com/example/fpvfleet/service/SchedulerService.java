package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.ScheduledJobDto;
import com.example.fpvfleet.dto.ScheduledJobDto.ScheduledTriggerDto;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.quartz.CronTrigger;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.impl.matchers.GroupMatcher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class SchedulerService {

    private final Scheduler scheduler;

    @PreAuthorize("hasRole('ADMIN')")
    public List<ScheduledJobDto> listJobs() {
        try {
            List<ScheduledJobDto> jobs = new ArrayList<>();
            for (JobKey key : scheduler.getJobKeys(GroupMatcher.anyJobGroup())) {
                JobDetail detail = scheduler.getJobDetail(key);
                List<ScheduledTriggerDto> triggers = new ArrayList<>();
                for (Trigger trigger : scheduler.getTriggersOfJob(key)) {
                    triggers.add(new ScheduledTriggerDto(
                            trigger.getKey().getName(),
                            trigger.getKey().getGroup(),
                            scheduler.getTriggerState(trigger.getKey()).name(),
                            trigger instanceof CronTrigger cron ? cron.getTimeZone().getID() : null,
                            trigger.getMisfireInstruction(),
                            new TreeMap<>(trigger.getJobDataMap().getWrappedMap()),
                            format(trigger.getPreviousFireTime()),
                            format(trigger.getNextFireTime())));
                }
                triggers.sort(Comparator.comparing(ScheduledTriggerDto::name));
                jobs.add(new ScheduledJobDto(
                        key.getName(),
                        key.getGroup(),
                        detail.getJobClass().getSimpleName(),
                        detail.isConcurrentExecutionDisallowed(),
                        new TreeMap<>(detail.getJobDataMap().getWrappedMap()),
                        triggers));
            }
            jobs.sort(Comparator.comparing(ScheduledJobDto::group).thenComparing(ScheduledJobDto::name));
            return jobs;
        } catch (SchedulerException e) {
            throw new IllegalStateException("Не вдалося прочитати розклад Quartz", e);
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void runNow(String group, String name, Map<String, Object> overrides) {
        JobKey key = JobKey.jobKey(name, group);
        try {
            if (!scheduler.checkExists(key)) {
                throw new ResourceNotFoundException("Завдання " + key + " не знайдено");
            }
            org.quartz.JobDataMap data = new org.quartz.JobDataMap();
            if (overrides != null) {
                data.putAll(overrides);
            }
            scheduler.triggerJob(key, data);
        } catch (SchedulerException e) {
            throw new IllegalStateException("Не вдалося запустити завдання " + key, e);
        }
    }

    private String format(Date date) {
        return date == null ? null : date.toInstant().toString();
    }
}
