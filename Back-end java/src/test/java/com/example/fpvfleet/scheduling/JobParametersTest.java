package com.example.fpvfleet.scheduling;

import org.junit.jupiter.api.Test;
import org.quartz.JobDataMap;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobParametersTest {

    @Test
    void requirePositiveInt_integerValue_returnsIt() {
        JobDataMap data = new JobDataMap(Map.of("retentionDays", 30));

        assertThat(JobParameters.requirePositiveInt(data, "retentionDays")).isEqualTo(30);
    }

    @Test
    void requirePositiveInt_numericString_isParsed() {
        JobDataMap data = new JobDataMap(Map.of("retentionDays", " 45 "));

        assertThat(JobParameters.requirePositiveInt(data, "retentionDays")).isEqualTo(45);
    }

    @Test
    void requirePositiveInt_misspelledKey_throwsWithKeyName() {
        JobDataMap data = new JobDataMap(Map.of("retentionDay", 30));

        assertThatThrownBy(() -> JobParameters.requirePositiveInt(data, "retentionDays"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retentionDays");
    }

    @Test
    void requirePositiveInt_notANumber_throws() {
        JobDataMap data = new JobDataMap(Map.of("batchSize", "many"));

        assertThatThrownBy(() -> JobParameters.requirePositiveInt(data, "batchSize"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("цілим числом");
    }

    @Test
    void requirePositiveInt_zero_throws() {
        JobDataMap data = new JobDataMap(Map.of("batchSize", 0));

        assertThatThrownBy(() -> JobParameters.requirePositiveInt(data, "batchSize"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("більшим за 0");
    }
}
