package com.example.fpvfleet.scheduling;

import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.slf4j.Logger;

public final class JobFailures {

    private JobFailures() {
    }

    public static JobExecutionException recordAndWaitForNextFire(Logger log, JobExecutionContext context, Exception cause) {
        log.error("Завдання {} (тригер {}) завершилось помилкою, наступна спроба буде за розкладом о {}: {}",
                context.getJobDetail().getKey(),
                context.getTrigger().getKey(),
                context.getNextFireTime(),
                cause.getMessage());
        JobExecutionException failure = new JobExecutionException(cause, false);
        failure.setUnscheduleFiringTrigger(false);
        failure.setUnscheduleAllTriggers(false);
        return failure;
    }
}
