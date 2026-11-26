package com.example.fpvfleet.scheduling;

import org.junit.jupiter.api.Test;
import org.quartz.CronTrigger;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.SimpleTrigger;
import org.quartz.Trigger;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class QuartzJobsConfigTest {

    private final QuartzJobsConfig config = new QuartzJobsConfig(
            new SchedulingProperties("Europe/Kyiv", "0 0 3 * * ?", "0 30 3 1 * ?", 60));

    private final JobDetail auditJob = config.auditCleanupJobDetail();
    private final JobDetail statsJob = config.flightStatsJobDetail();
    private final CronTrigger nightly = (CronTrigger) config.auditCleanupNightlyTrigger(auditJob);
    private final CronTrigger monthly = (CronTrigger) config.auditCleanupMonthlyTrigger(auditJob);
    private final SimpleTrigger stats = (SimpleTrigger) config.flightStatsTrigger(statsJob);

    @Test
    void triggers_pointToTheirJobByJobKey() {
        assertThat(nightly.getJobKey()).isEqualTo(QuartzJobsConfig.AUDIT_CLEANUP_JOB).isEqualTo(auditJob.getKey());
        assertThat(monthly.getJobKey()).isEqualTo(QuartzJobsConfig.AUDIT_CLEANUP_JOB);
        assertThat(stats.getJobKey()).isEqualTo(QuartzJobsConfig.FLIGHT_STATS_JOB).isEqualTo(statsJob.getKey());
    }

    @Test
    void jobsAndTriggers_haveExplicitNamesAndGroups() {
        assertThat(auditJob.getKey().getName()).isEqualTo("audit-cleanup");
        assertThat(auditJob.getKey().getGroup()).isEqualTo("fleet-maintenance");
        assertThat(statsJob.getKey().getName()).isEqualTo("flight-stats");
        assertThat(statsJob.getKey().getGroup()).isEqualTo("fleet-reporting");
        List<Trigger> triggers = List.of(nightly, monthly, stats);
        assertThat(triggers).extracting(trigger -> trigger.getKey().getName())
                .containsExactly("audit-cleanup-nightly", "audit-cleanup-monthly-deep", "flight-stats-periodic");
        assertThat(triggers).extracting(trigger -> trigger.getKey().getGroup())
                .containsExactly("fleet-maintenance", "fleet-maintenance", "fleet-reporting");
    }

    @Test
    void auditCleanupJob_hasTwoTriggers() {
        assertThat(List.of(nightly, monthly, stats))
                .filteredOn(trigger -> trigger.getJobKey().equals(auditJob.getKey()))
                .hasSize(2);
    }

    @Test
    void jobDetails_areDurableAndDisallowConcurrentExecution() {
        assertThat(auditJob.isDurable()).isTrue();
        assertThat(statsJob.isDurable()).isTrue();
        assertThat(auditJob.isConcurrentExecutionDisallowed()).isTrue();
        assertThat(statsJob.isConcurrentExecutionDisallowed()).isTrue();
    }

    @Test
    void mergedJobDataMap_triggerValueWinsAndOtherKeysKeepJobDefaults() {
        JobDataMap merged = mergeLikeQuartz(auditJob, monthly);

        assertThat(merged.getInt(AuditCleanupJob.RETENTION_DAYS)).isEqualTo(QuartzJobsConfig.DEEP_CLEANUP_RETENTION_DAYS);
        assertThat(merged.getInt(AuditCleanupJob.BATCH_SIZE)).isEqualTo(QuartzJobsConfig.DEFAULT_BATCH_SIZE);
    }

    @Test
    void mergedJobDataMap_triggerWithoutOverrides_usesJobDefaults() {
        JobDataMap merged = mergeLikeQuartz(auditJob, nightly);

        assertThat(merged.getInt(AuditCleanupJob.RETENTION_DAYS)).isEqualTo(QuartzJobsConfig.DEFAULT_RETENTION_DAYS);
        assertThat(merged.getInt(AuditCleanupJob.BATCH_SIZE)).isEqualTo(QuartzJobsConfig.DEFAULT_BATCH_SIZE);
    }

    @Test
    void everyTrigger_hasExplicitMisfireInstruction() {
        assertThat(nightly.getMisfireInstruction()).isEqualTo(CronTrigger.MISFIRE_INSTRUCTION_DO_NOTHING);
        assertThat(monthly.getMisfireInstruction()).isEqualTo(CronTrigger.MISFIRE_INSTRUCTION_FIRE_ONCE_NOW);
        assertThat(stats.getMisfireInstruction())
                .isEqualTo(SimpleTrigger.MISFIRE_INSTRUCTION_RESCHEDULE_NEXT_WITH_REMAINING_COUNT);
    }

    @Test
    void cronTriggers_useConfiguredTimeZoneInsteadOfServerZone() {
        assertThat(nightly.getTimeZone().getID()).isEqualTo("Europe/Kyiv");
        assertThat(monthly.getTimeZone().getID()).isEqualTo("Europe/Kyiv");
    }

    @Test
    void cronTriggers_unknownTimeZoneId_fallsBackToGmt() {
        QuartzJobsConfig unknownZone = new QuartzJobsConfig(
                new SchedulingProperties("Mars/Olympus_Mons", "0 0 3 * * ?", "0 30 3 1 * ?", 60));

        CronTrigger trigger = (CronTrigger) unknownZone.auditCleanupNightlyTrigger(unknownZone.auditCleanupJobDetail());

        assertThat(trigger.getTimeZone().getID()).isEqualTo("GMT");
    }

    @Test
    void schedulingProperties_blankValues_useDocumentedDefaults() {
        SchedulingProperties defaults = new SchedulingProperties(" ", null, "", 0);

        assertThat(defaults.timeZone()).isEqualTo("Europe/Kyiv");
        assertThat(defaults.auditCleanupCron()).isEqualTo("0 0 3 * * ?");
        assertThat(defaults.auditDeepCleanupCron()).isEqualTo("0 30 3 1 * ?");
        assertThat(defaults.flightStatsIntervalMinutes()).isEqualTo(60);
    }

    @Test
    void applicationYml_usesJdbcStoreAndNeverInitializesSchema() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties properties = yaml.getObject();

        assertThat(properties).isNotNull();
        assertThat(properties.getProperty("spring.quartz.job-store-type")).isEqualTo("jdbc");
        assertThat(properties.getProperty("spring.quartz.jdbc.initialize-schema")).isEqualTo("never");
    }

    private JobDataMap mergeLikeQuartz(JobDetail jobDetail, Trigger trigger) {
        JobDataMap merged = new JobDataMap(jobDetail.getJobDataMap());
        merged.putAll(trigger.getJobDataMap());
        return merged;
    }
}
