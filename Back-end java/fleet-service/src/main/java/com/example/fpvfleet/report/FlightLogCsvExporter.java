package com.example.fpvfleet.report;

import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.repository.FlightLogRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

@Slf4j
@Component
public class FlightLogCsvExporter {

    static final String HEADER = "id,flight_date,time_zone,pilot,drone,environment,duration_minutes,notes";
    static final char BOM = '﻿';

    private final FlightLogRepository repository;
    private final ReportProperties properties;
    private final TransactionTemplate readOnly;
    private final Clock clock;

    public FlightLogCsvExporter(FlightLogRepository repository, ReportProperties properties,
                                PlatformTransactionManager transactionManager, Clock clock) {
        this.repository = repository;
        this.clock = clock;
        this.properties = properties;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
    }

    public long export(OutputStream output) throws IOException {
        Writer writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        writer.write(BOM);
        writer.write(HEADER);
        writer.write("\r\n");
        long afterId = 0;
        long rows = 0;
        while (true) {
            long cursor = afterId;
            List<String> page = readOnly.execute(status -> repository
                    .findPageAfter(cursor, Limit.of(properties.csvPageSize())).stream()
                    .map(this::line)
                    .toList());
            if (page == null || page.isEmpty()) {
                break;
            }
            for (String line : page) {
                writer.write(line);
                writer.write("\r\n");
            }
            writer.flush();
            rows += page.size();
            afterId = Long.parseLong(page.get(page.size() - 1).substring(0, page.get(page.size() - 1).indexOf(',')));
        }
        writer.flush();
        log.info("CSV-експорт польотів завершено: {} рядків", rows);
        return rows;
    }

    String line(FlightLog flight) {
        return String.join(",",
                String.valueOf(flight.getId()),
                StatementCalculator.DATE_TIME.format(
                        StatementCalculator.toReportZone(flight.getFlightDate(), clock, properties)),
                properties.timeZone().getId(),
                cell(flight.getPilot().getUsername()),
                cell(flight.getDrone() == null ? "" : flight.getDrone().getName()),
                cell(flight.getEnvironment()),
                String.valueOf(flight.getDurationMinutes()),
                cell(flight.getNotes()));
    }

    static String cell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String safe = "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private record CsvRow(long id, String line) {
    }
}
