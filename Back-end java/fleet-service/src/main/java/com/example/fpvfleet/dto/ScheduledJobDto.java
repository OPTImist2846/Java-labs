package com.example.fpvfleet.dto;

import java.util.List;
import java.util.Map;

public record ScheduledJobDto(
        String name,
        String group,
        String jobClass,
        boolean concurrentExecutionDisallowed,
        Map<String, Object> defaults,
        List<ScheduledTriggerDto> triggers) {

    public record ScheduledTriggerDto(
            String name,
            String group,
            String state,
            String timeZone,
            int misfireInstruction,
            Map<String, Object> overrides,
            String previousFireTime,
            String nextFireTime) {
    }
}
