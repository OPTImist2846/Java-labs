package com.example.fpvfleet.service;

import com.example.fpvfleet.dto.ScheduledJobDto;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.scheduling.QuartzJobsConfig;
import com.example.fpvfleet.scheduling.SchedulingProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class SchedulerServiceTest {

    @Mock
    private Scheduler scheduler;

    private final QuartzJobsConfig config = new QuartzJobsConfig(
            new SchedulingProperties("Europe/Kyiv", "0 0 3 * * ?", "0 30 3 1 * ?", 60));

    @Test
    void listJobs_returnsJobsWithDefaultsAndTriggerOverrides() throws Exception {
        JobDetail detail = config.auditCleanupJobDetail();
        Trigger nightly = config.auditCleanupNightlyTrigger(detail);
        Trigger monthly = config.auditCleanupMonthlyTrigger(detail);
        given(scheduler.getJobKeys(any())).willReturn(Set.of(detail.getKey()));
        given(scheduler.getJobDetail(detail.getKey())).willReturn(detail);
        willReturn(List.of(nightly, monthly)).given(scheduler).getTriggersOfJob(detail.getKey());
        given(scheduler.getTriggerState(any())).willReturn(Trigger.TriggerState.NORMAL);

        List<ScheduledJobDto> jobs = new SchedulerService(scheduler).listJobs();

        assertThat(jobs).singleElement().satisfies(job -> {
            assertThat(job.name()).isEqualTo("audit-cleanup");
            assertThat(job.concurrentExecutionDisallowed()).isTrue();
            assertThat(job.defaults()).containsEntry("retentionDays", 90).containsEntry("batchSize", 500);
            assertThat(job.triggers()).extracting(ScheduledJobDto.ScheduledTriggerDto::name)
                    .containsExactly("audit-cleanup-monthly-deep", "audit-cleanup-nightly");
            assertThat(job.triggers().get(0).overrides()).containsEntry("retentionDays", 30);
            assertThat(job.triggers().get(0).timeZone()).isEqualTo("Europe/Kyiv");
        });
    }

    @Test
    void listJobs_schedulerFailure_throwsIllegalState() throws Exception {
        given(scheduler.getJobKeys(any())).willThrow(new SchedulerException("down"));

        assertThatThrownBy(() -> new SchedulerService(scheduler).listJobs())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void runNow_existingJob_triggersWithOverrides() throws Exception {
        JobKey key = QuartzJobsConfig.FLIGHT_STATS_JOB;
        given(scheduler.checkExists(key)).willReturn(true);

        new SchedulerService(scheduler).runNow(key.getGroup(), key.getName(), Map.of("periodDays", 7));

        ArgumentCaptor<JobDataMap> data = ArgumentCaptor.forClass(JobDataMap.class);
        then(scheduler).should().triggerJob(eq(key), data.capture());
        assertThat(data.getValue().getInt("periodDays")).isEqualTo(7);
    }

    @Test
    void runNow_unknownJob_throwsNotFoundAndDoesNotTrigger() throws Exception {
        given(scheduler.checkExists(any(JobKey.class))).willReturn(false);

        assertThatThrownBy(() -> new SchedulerService(scheduler).runNow("nope", "missing", null))
                .isInstanceOf(ResourceNotFoundException.class);
        then(scheduler).should(never()).triggerJob(any(JobKey.class), any(JobDataMap.class));
    }
}
