package com.example.fpvfleet.scheduling;

import com.example.fpvfleet.service.AuditRetentionService;
import com.example.fpvfleet.service.FlightStatsService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.Trigger;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
class JobExecutionTest {

    @Mock
    private AuditRetentionService auditRetentionService;

    @Mock
    private FlightStatsService flightStatsService;

    private final QuartzJobsConfig config = new QuartzJobsConfig(
            new SchedulingProperties("Europe/Kyiv", "0 0 3 * * ?", "0 30 3 1 * ?", 60));

    @Test
    void auditCleanupJob_readsMergedParametersAndCallsServiceOnce() throws Exception {
        JobDetail detail = config.auditCleanupJobDetail();
        JobExecutionContext context = context(detail, config.auditCleanupMonthlyTrigger(detail));

        auditJob().executeInternal(context);

        then(auditRetentionService).should(times(1))
                .purgeOlderThan(QuartzJobsConfig.DEEP_CLEANUP_RETENTION_DAYS, QuartzJobsConfig.DEFAULT_BATCH_SIZE);
    }

    @Test
    void flightStatsJob_readsDefaultPeriodAndCallsServiceOnce() throws Exception {
        JobDetail detail = config.flightStatsJobDetail();
        JobExecutionContext context = context(detail, config.flightStatsTrigger(detail));

        statsJob().executeInternal(context);

        then(flightStatsService).should(times(1)).recalculate(QuartzJobsConfig.DEFAULT_PERIOD_DAYS);
    }

    @Test
    void auditCleanupJob_missingParameter_failsExplicitlyWithoutCallingService() {
        JobExecutionContext context = contextWithData(new JobDataMap(Map.of("retentionDayz", 30, "batchSize", 100)));

        assertThatThrownBy(() -> auditJob().executeInternal(context))
                .isInstanceOf(JobExecutionException.class)
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retentionDays");
        then(auditRetentionService).should(never()).purgeOlderThan(anyInt(), anyInt());
    }

    @Test
    void flightStatsJob_serviceFailure_isRecordedAndWaitsForNextFireWithoutRefire() {
        JobExecutionContext context = contextWithData(new JobDataMap(Map.of(FlightStatsJob.PERIOD_DAYS, 30)));
        given(flightStatsService.recalculate(30)).willThrow(new IllegalStateException("БД недоступна"));

        assertThatThrownBy(() -> statsJob().executeInternal(context))
                .isInstanceOfSatisfying(JobExecutionException.class, failure -> {
                    assertThat(failure.refireImmediately()).isFalse();
                    assertThat(failure.unscheduleFiringTrigger()).isFalse();
                    assertThat(failure.unscheduleAllTriggers()).isFalse();
                });
        then(flightStatsService).should(times(1)).recalculate(30);
    }

    @Test
    void jobClasses_disallowConcurrentExecution() {
        assertThat(AuditCleanupJob.class.isAnnotationPresent(DisallowConcurrentExecution.class)).isTrue();
        assertThat(FlightStatsJob.class.isAnnotationPresent(DisallowConcurrentExecution.class)).isTrue();
    }

    private AuditCleanupJob auditJob() {
        AuditCleanupJob job = new AuditCleanupJob();
        job.setAuditRetentionService(auditRetentionService);
        return job;
    }

    private FlightStatsJob statsJob() {
        FlightStatsJob job = new FlightStatsJob();
        job.setFlightStatsService(flightStatsService);
        return job;
    }

    private JobExecutionContext context(JobDetail detail, Trigger trigger) {
        JobDataMap merged = new JobDataMap(detail.getJobDataMap());
        merged.putAll(trigger.getJobDataMap());
        JobExecutionContext context = mock(JobExecutionContext.class);
        given(context.getMergedJobDataMap()).willReturn(merged);
        return context;
    }

    private JobExecutionContext contextWithData(JobDataMap data) {
        JobDetail detail = config.flightStatsJobDetail();
        Trigger trigger = config.flightStatsTrigger(detail);
        JobExecutionContext context = mock(JobExecutionContext.class);
        given(context.getMergedJobDataMap()).willReturn(data);
        given(context.getJobDetail()).willReturn(detail);
        given(context.getTrigger()).willReturn(trigger);
        return context;
    }
}
