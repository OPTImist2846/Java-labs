package com.example.fpvfleet.scheduling;

import com.example.fpvfleet.service.AuditRetentionService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobDataMap;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

@Slf4j
@DisallowConcurrentExecution
public class AuditCleanupJob extends QuartzJobBean {

    public static final String RETENTION_DAYS = "retentionDays";
    public static final String BATCH_SIZE = "batchSize";

    private AuditRetentionService auditRetentionService;

    @Autowired
    public void setAuditRetentionService(AuditRetentionService auditRetentionService) {
        this.auditRetentionService = auditRetentionService;
    }

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        JobDataMap data = context.getMergedJobDataMap();
        try {
            int retentionDays = JobParameters.requirePositiveInt(data, RETENTION_DAYS);
            int batchSize = JobParameters.requirePositiveInt(data, BATCH_SIZE);
            auditRetentionService.purgeOlderThan(retentionDays, batchSize);
        } catch (RuntimeException e) {
            throw JobFailures.recordAndWaitForNextFire(log, context, e);
        }
    }
}
