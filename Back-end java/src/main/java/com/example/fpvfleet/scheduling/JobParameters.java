package com.example.fpvfleet.scheduling;

import org.quartz.JobDataMap;

public final class JobParameters {

    private JobParameters() {
    }

    public static int requirePositiveInt(JobDataMap data, String key) {
        if (!data.containsKey(key)) {
            throw new IllegalStateException("У JobDataMap відсутній обов'язковий параметр '" + key + "'");
        }
        Object raw = data.get(key);
        int value;
        try {
            value = raw instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Параметр '" + key + "' має бути цілим числом, отримано '" + raw + "'", e);
        }
        if (value < 1) {
            throw new IllegalStateException("Параметр '" + key + "' має бути більшим за 0, отримано " + value);
        }
        return value;
    }
}
