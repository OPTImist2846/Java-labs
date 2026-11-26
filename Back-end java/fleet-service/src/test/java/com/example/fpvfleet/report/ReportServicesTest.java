package com.example.fpvfleet.report;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.repository.DroneRepository;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

class ReportServicesTest {

    private final PilotRepository pilots = mock(PilotRepository.class);
    private final DroneRepository drones = mock(DroneRepository.class);
    private final FlightLogRepository flights = mock(FlightLogRepository.class);
    private final GeneratedDocumentRepository documents = mock(GeneratedDocumentRepository.class);
    private final PdfRenderer renderer = mock(PdfRenderer.class);
    private final AuthenticatedUser user = mock(AuthenticatedUser.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T20:00:00Z"), ZoneId.of("UTC"));
    private final ReportProperties properties =
            new ReportProperties(ZoneId.of("Europe/Kyiv"), "грн", null, 120, 10, 3, 500);
    private final ReportService reportService =
            new ReportService(pilots, drones, flights, renderer, user, properties, clock);
    private final StoredStatementService stored = new StoredStatementService(reportService, renderer, documents,
            properties, mock(PlatformTransactionManager.class), clock);
    private final Pilot pilot = Pilot.builder().id(6L).username("ace").email("ace@fpv.local").role("PILOT").build();

    @BeforeEach
    void setUp() {
        given(pilots.findById(6L)).willReturn(Optional.of(pilot));
        given(user.hasRole("ADMIN")).willReturn(true);
        given(renderer.render(anyString(), any())).willReturn("%PDF-1.7 test".getBytes());
    }

    @Test
    void statement_isRenderedFromDtoForThePeriod() {
        RenderedDocument document = reportService.statement(6L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        assertThat(document.fileName()).isEqualTo("ST-6-20261001-20261031.pdf");
        assertThat(document.stored()).isFalse();
        assertThat(document.sha256()).hasSize(64);
        then(flights).should().findForStatement(6L, LocalDateTime.of(2026, 9, 30, 21, 0),
                LocalDateTime.of(2026, 10, 31, 22, 0));
        then(renderer).should().render(eq(ReportService.STATEMENT_TEMPLATE), any(StatementDocument.class));
    }

    @Test
    void statement_rejectsBadPeriodUnknownPilotAndForeignUser() {
        assertThatThrownBy(() -> reportService.statement(6L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reportService.statement(6L, LocalDate.of(2024, 1, 1), LocalDate.of(2026, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> reportService.statement(99L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2)))
                .isInstanceOf(ResourceNotFoundException.class);

        given(user.hasRole("ADMIN")).willReturn(false);
        given(user.username()).willReturn("intruder");
        assertThatThrownBy(() -> reportService.statement(6L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2)))
                .isInstanceOf(AccessDeniedException.class);
        given(user.username()).willReturn("ace");
        assertThat(reportService.statement(6L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 2))).isNotNull();
    }

    @Test
    void dronesReport_overLimitFailsWithClearMessage() {
        given(drones.count()).willReturn(4L);

        assertThatThrownBy(reportService::dronesReport)
                .isInstanceOf(ReportTooLargeException.class)
                .hasMessageContaining("4").hasMessageContaining("3").hasMessageContaining("CSV");
        then(renderer).should(never()).render(anyString(), any());
    }

    @Test
    void dronesReport_buildsRowsInReportZone() {
        Drone drone = Drone.builder().id(1L).name("Nazgul").pilot(pilot).build();
        drone.setCreatedBy("admin");
        drone.setCreatedAt(LocalDateTime.of(2026, 11, 26, 8, 0));
        given(drones.count()).willReturn(1L);
        given(drones.findAll(any(Sort.class))).willReturn(List.of(drone));

        RenderedDocument document = reportService.dronesReport();

        assertThat(document.fileName()).isEqualTo("drones-20261126.pdf");
        then(renderer).should().render(eq(ReportService.DRONES_TEMPLATE),
                org.mockito.ArgumentMatchers.<Object>argThat(doc -> doc instanceof DroneListDocument list
                        && list.rows().get(0).createdAt().equals("26.11.2026 10:00")
                        && list.rows().get(0).frameSize().isEmpty()));
    }

    @Test
    void monthly_storedDocumentIsReturnedWithoutRendering() {
        given(documents.findByKey("monthly-statement:6:2026-10")).willReturn(Optional.of(GeneratedDocument.builder()
                .key("monthly-statement:6:2026-10").fileName("MS-6-2026-10.pdf").content(new byte[]{1, 2})
                .sha256("abc").build()));

        RenderedDocument document = stored.monthly(6L, YearMonth.of(2026, 10));

        assertThat(document.stored()).isTrue();
        assertThat(document.content()).containsExactly(1, 2);
        then(renderer).should(never()).render(anyString(), any());
    }

    @Test
    void monthly_firstRequestRendersAndSaves() {
        given(documents.findByKey(anyString())).willReturn(Optional.empty());

        RenderedDocument document = stored.monthly(6L, YearMonth.of(2026, 10));

        assertThat(document.stored()).isFalse();
        assertThat(document.fileName()).isEqualTo("MS-6-2026-10.pdf");
        then(documents).should().saveAndFlush(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getKey().equals("monthly-statement:6:2026-10") && saved.getSha256().equals(document.sha256())));
    }

    @Test
    void monthly_currentOrFutureMonthIsRejected() {
        given(documents.findByKey(anyString())).willReturn(Optional.empty());

        assertThatThrownBy(() -> stored.monthly(6L, YearMonth.of(2026, 11)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("завершений");
        assertThatThrownBy(() -> stored.monthly(6L, YearMonth.of(2027, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void monthly_concurrentSaveReturnsTheWinnerDocument() {
        GeneratedDocument winner = GeneratedDocument.builder().key("monthly-statement:6:2026-10")
                .fileName("MS-6-2026-10.pdf").content(new byte[]{9}).sha256("winner").build();
        given(documents.findByKey(anyString())).willReturn(Optional.empty(), Optional.of(winner));
        given(documents.saveAndFlush(any())).willThrow(new DataIntegrityViolationException("duplicate"));

        RenderedDocument document = stored.monthly(6L, YearMonth.of(2026, 10));

        assertThat(document.stored()).isTrue();
        assertThat(document.sha256()).isEqualTo("winner");
    }
}
