package com.example.fpvfleet.report;

import java.util.List;

public record StatementDocument(
        String number,
        String title,
        String pilotName,
        String pilotEmail,
        String period,
        String issuedAt,
        String timeZone,
        String rate,
        List<StatementLine> lines,
        int totalFlights,
        int totalMinutes,
        String subtotal,
        String discountLabel,
        String discount,
        String total) {
}
