package com.example.fpvfleet.report;

import com.example.fpvfleet.audit.CurrentAuditor;
import com.example.fpvfleet.entity.Pilot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Optional;

@Slf4j
@Service
public class StoredStatementService {

    private final ReportService reportService;
    private final PdfRenderer renderer;
    private final GeneratedDocumentRepository repository;
    private final ReportProperties properties;
    private final TransactionTemplate readOnly;
    private final TransactionTemplate writing;
    private final Clock clock;

    public StoredStatementService(ReportService reportService, PdfRenderer renderer,
                                  GeneratedDocumentRepository repository, ReportProperties properties,
                                  PlatformTransactionManager transactionManager, Clock clock) {
        this.reportService = reportService;
        this.renderer = renderer;
        this.repository = repository;
        this.properties = properties;
        this.readOnly = new TransactionTemplate(transactionManager);
        this.readOnly.setReadOnly(true);
        this.writing = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    public RenderedDocument monthly(Long pilotId, YearMonth month) {
        String key = "monthly-statement:" + pilotId + ":" + month;
        Pilot pilot = readOnly.execute(status -> reportService.accessiblePilot(pilotId));
        Optional<RenderedDocument> stored = find(key);
        if (stored.isPresent()) {
            log.info("Документ {} повернуто зі сховища, sha256 {}", key, stored.get().sha256());
            return stored.get();
        }
        if (!month.isBefore(YearMonth.now(clock.withZone(properties.timeZone())))) {
            throw new IllegalArgumentException("Місячну виписку можна отримати лише за завершений місяць, " + month
                    + " ще триває або не настав");
        }
        String number = "MS-" + pilotId + "-" + month;
        StatementDocument document = readOnly.execute(status -> reportService.buildStatement(
                "Місячна виписка польотів", number, pilot, month.atDay(1), month.atEndOfMonth()));
        byte[] pdf = renderer.render(ReportService.STATEMENT_TEMPLATE, document);
        GeneratedDocument entity = GeneratedDocument.builder()
                .key(key)
                .fileName(number + ".pdf")
                .content(pdf)
                .sha256(DocumentHashes.sha256(pdf))
                .createdAt(LocalDateTime.now(clock))
                .createdBy(CurrentAuditor.resolve())
                .build();
        try {
            writing.executeWithoutResult(status -> repository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException race) {
            log.info("Документ {} паралельно збережено іншим запитом, повертаю збережену версію", key);
            return find(key).orElseThrow(() -> race);
        }
        log.info("Документ {} сформовано і збережено, sha256 {}", key, entity.getSha256());
        return new RenderedDocument(entity.getFileName(), pdf, entity.getSha256(), false);
    }

    private Optional<RenderedDocument> find(String key) {
        return readOnly.execute(status -> repository.findByKey(key)
                .map(document -> new RenderedDocument(document.getFileName(), document.getContent(),
                        document.getSha256(), true)));
    }
}
