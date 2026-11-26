package com.example.fpvfleet.scheduling;

import com.example.fpvfleet.service.FlightStatsService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

@Slf4j
@DisallowConcurrentExecution
public class FlightStatsJob extends QuartzJobBean {

    public static final String PERIOD_DAYS = "periodDays";

    private FlightStatsService flightStatsService;

    @Autowired
    public void setFlightStatsService(FlightStatsService flightStatsService) {
        this.flightStatsService = flightStatsService;
    }

    @Override
    protected void executeInternal(JobExecutionContext context) throws JobExecutionException {
        try {
            int periodDays = JobParameters.requirePositiveInt(context.getMergedJobDataMap(), PERIOD_DAYS);
            flightStatsService.recalculate(periodDays);
        } catch (RuntimeException e) {
            throw JobFailures.recordAndWaitForNextFire(log, context, e);
        }
    }
}
