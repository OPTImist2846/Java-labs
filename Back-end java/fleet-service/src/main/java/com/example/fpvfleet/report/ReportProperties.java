package com.example.fpvfleet.report;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.ZoneId;

@ConfigurationProperties(prefix = "fleet.reports")
public record ReportProperties(
        ZoneId timeZone,
        String currency,
        BigDecimal ratePerMinute,
        int discountThresholdMinutes,
        int discountPercent,
        int maxRows,
        int csvPageSize) {

    public ReportProperties {
        if (timeZone == null) {
            timeZone = ZoneId.of("Europe/Kyiv");
        }
        if (currency == null || currency.isBlank()) {
            currency = "грн";
        }
        if (ratePerMinute == null) {
            ratePerMinute = new BigDecimal("2.50");
        }
        if (maxRows <= 0) {
            maxRows = 500;
        }
        if (csvPageSize <= 0) {
            csvPageSize = 500;
        }
    }
}
