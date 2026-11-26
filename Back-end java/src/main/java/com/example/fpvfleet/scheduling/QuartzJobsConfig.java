package com.example.fpvfleet.scheduling;

import org.quartz.CronScheduleBuilder;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.TimeZone;

@Configuration
@EnableConfigurationProperties(SchedulingProperties.class)
public class QuartzJobsConfig {

    public static final String MAINTENANCE_GROUP = "fleet-maintenance";
    public static final String REPORTING_GROUP = "fleet-reporting";

    public static final JobKey AUDIT_CLEANUP_JOB = JobKey.jobKey("audit-cleanup", MAINTENANCE_GROUP);
    public static final JobKey FLIGHT_STATS_JOB = JobKey.jobKey("flight-stats", REPORTING_GROUP);

    public static final String AUDIT_NIGHTLY_TRIGGER = "audit-cleanup-nightly";
    public static final String AUDIT_MONTHLY_TRIGGER = "audit-cleanup-monthly-deep";
    public static final String FLIGHT_STATS_TRIGGER = "flight-stats-periodic";

    public static final int DEFAULT_RETENTION_DAYS = 90;
    public static final int DEFAULT_BATCH_SIZE = 500;
    public static final int DEEP_CLEANUP_RETENTION_DAYS = 30;
    public static final int DEFAULT_PERIOD_DAYS = 30;

    private final SchedulingProperties properties;

    public QuartzJobsConfig(SchedulingProperties properties) {
        this.properties = properties;
    }

    @Bean
    public JobDetail auditCleanupJobDetail() {
        return JobBuilder.newJob(AuditCleanupJob.class)
                .withIdentity(AUDIT_CLEANUP_JOB)
                .withDescription("Видалення застарілих записів журналу аудиту")
                .usingJobData(AuditCleanupJob.RETENTION_DAYS, DEFAULT_RETENTION_DAYS)
                .usingJobData(AuditCleanupJob.BATCH_SIZE, DEFAULT_BATCH_SIZE)
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger auditCleanupNightlyTrigger(@Qualifier("auditCleanupJobDetail") JobDetail jobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .withIdentity(AUDIT_NIGHTLY_TRIGGER, MAINTENANCE_GROUP)
                .withDescription("Щоночі видаляє записи, старші за значення retentionDays з JobDetail")
                .withSchedule(CronScheduleBuilder.cronSchedule(properties.auditCleanupCron())
                        .inTimeZone(zone())
                        .withMisfireHandlingInstructionDoNothing())
                .build();
    }

    @Bean
    public Trigger auditCleanupMonthlyTrigger(@Qualifier("auditCleanupJobDetail") JobDetail jobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .withIdentity(AUDIT_MONTHLY_TRIGGER, MAINTENANCE_GROUP)
                .withDescription("Раз на місяць глибоке очищення: перевизначає retentionDays")
                .usingJobData(AuditCleanupJob.RETENTION_DAYS, DEEP_CLEANUP_RETENTION_DAYS)
                .withSchedule(CronScheduleBuilder.cronSchedule(properties.auditDeepCleanupCron())
                        .inTimeZone(zone())
                        .withMisfireHandlingInstructionFireAndProceed())
                .build();
    }

    @Bean
    public JobDetail flightStatsJobDetail() {
        return JobBuilder.newJob(FlightStatsJob.class)
                .withIdentity(FLIGHT_STATS_JOB)
                .withDescription("Перерахунок статистики польотів пілотів за період")
                .usingJobData(FlightStatsJob.PERIOD_DAYS, DEFAULT_PERIOD_DAYS)
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger flightStatsTrigger(@Qualifier("flightStatsJobDetail") JobDetail jobDetail) {
        return TriggerBuilder.newTrigger()
                .forJob(jobDetail)
                .withIdentity(FLIGHT_STATS_TRIGGER, REPORTING_GROUP)
                .withDescription("Періодичний перерахунок статистики")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInMinutes(properties.flightStatsIntervalMinutes())
                        .repeatForever()
                        .withMisfireHandlingInstructionNextWithRemainingCount())
                .build();
    }

    TimeZone zone() {
        return TimeZone.getTimeZone(properties.timeZone());
    }
}
