package com.example.fpvfleet.report;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    public static final String SOURCE_HEADER = "X-Document-Source";
    public static final String SHA_HEADER = "X-Document-Sha256";

    private final ReportService reportService;
    private final StoredStatementService storedStatementService;
    private final FlightLogCsvExporter csvExporter;
    private final Clock clock;

    @GetMapping("/pilots/{pilotId}/statement.pdf")
    public ResponseEntity<byte[]> statement(
            @PathVariable Long pilotId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return pdf(reportService.statement(pilotId, from, to));
    }

    @GetMapping("/pilots/{pilotId}/monthly/{month}.pdf")
    public ResponseEntity<byte[]> monthly(@PathVariable Long pilotId,
                                          @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return pdf(storedStatementService.monthly(pilotId, month));
    }

    @GetMapping("/drones.pdf")
    public ResponseEntity<byte[]> drones() {
        return pdf(reportService.dronesReport());
    }

    @GetMapping("/flight-logs.csv")
    public ResponseEntity<StreamingResponseBody> flightLogsCsv() {
        String fileName = "flight-logs-" + DateTimeFormatter.BASIC_ISO_DATE.format(LocalDate.now(clock)) + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .body(csvExporter::export);
    }

    static ResponseEntity<byte[]> pdf(RenderedDocument document) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(document.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(document.fileName()).build().toString())
                .header(SOURCE_HEADER, document.stored() ? "stored" : "generated")
                .header(SHA_HEADER, document.sha256())
                .eTag("\"" + document.sha256() + "\"")
                .body(document.content());
    }
}
