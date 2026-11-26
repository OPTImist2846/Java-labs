package com.example.fpvfleet.report;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.repository.DroneRepository;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class ReportService {

    static final String STATEMENT_TEMPLATE = "statement.ftlh";
    static final String DRONES_TEMPLATE = "drones.ftlh";
    static final int MAX_PERIOD_DAYS = 366;
    private static final DateTimeFormatter COMPACT = DateTimeFormatter.BASIC_ISO_DATE;

    private final PilotRepository pilotRepository;
    private final DroneRepository droneRepository;
    private final FlightLogRepository flightLogRepository;
    private final PdfRenderer renderer;
    private final AuthenticatedUser authenticatedUser;
    private final ReportProperties properties;
    private final StatementCalculator calculator;
    private final Clock clock;

    public ReportService(PilotRepository pilotRepository, DroneRepository droneRepository,
                         FlightLogRepository flightLogRepository, PdfRenderer renderer,
                         AuthenticatedUser authenticatedUser, ReportProperties properties, Clock clock) {
        this.pilotRepository = pilotRepository;
        this.droneRepository = droneRepository;
        this.flightLogRepository = flightLogRepository;
        this.renderer = renderer;
        this.authenticatedUser = authenticatedUser;
        this.properties = properties;
        this.calculator = new StatementCalculator(properties, clock);
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RenderedDocument statement(Long pilotId, LocalDate from, LocalDate to) {
        if (from.isAfter(to) || from.plusDays(MAX_PERIOD_DAYS).isBefore(to)) {
            throw new IllegalArgumentException("Період має бути від 1 до " + MAX_PERIOD_DAYS + " днів, from <= to");
        }
        Pilot pilot = accessiblePilot(pilotId);
        String number = "ST-" + pilotId + "-" + COMPACT.format(from) + "-" + COMPACT.format(to);
        StatementDocument document = buildStatement("Виписка польотів", number, pilot, from, to);
        byte[] pdf = renderer.render(STATEMENT_TEMPLATE, document);
        return new RenderedDocument(number + ".pdf", pdf, DocumentHashes.sha256(pdf), false);
    }

    StatementDocument buildStatement(String title, String number, Pilot pilot, LocalDate from, LocalDate to) {
        List<FlightLog> flights = flightLogRepository.findForStatement(pilot.getId(),
                StatementCalculator.toStorage(from, clock, properties),
                StatementCalculator.toStorage(to.plusDays(1), clock, properties));
        return calculator.build(title, number, pilot, from, to, flights);
    }

    @Transactional(readOnly = true)
    public RenderedDocument dronesReport() {
        long count = droneRepository.count();
        if (count > properties.maxRows()) {
            throw new ReportTooLargeException(count, properties.maxRows());
        }
        List<DroneListRow> rows = new ArrayList<>();
        for (Drone drone : droneRepository.findAll(Sort.by("id"))) {
            rows.add(new DroneListRow(rows.size() + 1, drone.getId(), drone.getName(),
                    drone.getFrameSize() == null ? "" : drone.getFrameSize(),
                    drone.getPilot().getUsername(),
                    drone.getCreatedBy() == null ? "" : drone.getCreatedBy(),
                    drone.getCreatedAt() == null ? "" : StatementCalculator.DATE_TIME.format(
                            StatementCalculator.toReportZone(drone.getCreatedAt(), clock, properties))));
        }
        DroneListDocument document = new DroneListDocument("Реєстр дронів",
                StatementCalculator.DATE_TIME.format(clock.instant().atZone(properties.timeZone())),
                properties.timeZone().getId(), rows.size(), List.copyOf(rows));
        byte[] pdf = renderer.render(DRONES_TEMPLATE, document);
        log.info("Сформовано PDF-реєстр дронів: {} рядків, {} байт", rows.size(), pdf.length);
        return new RenderedDocument("drones-" + COMPACT.format(LocalDate.now(clock)) + ".pdf", pdf,
                DocumentHashes.sha256(pdf), false);
    }

    Pilot accessiblePilot(Long pilotId) {
        Pilot pilot = pilotRepository.findById(pilotId)
                .orElseThrow(() -> new ResourceNotFoundException("Пілота з ID " + pilotId + " не знайдено"));
        if (!authenticatedUser.hasRole("ADMIN") && !pilot.getUsername().equals(authenticatedUser.username())) {
            throw new AccessDeniedException("документи пілота доступні лише йому та адміністратору");
        }
        return pilot;
    }
}
