package com.example.fpvfleet.report;

import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.repository.FlightLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class FlightLogCsvExporterTest {

    private final FlightLogRepository repository = mock(FlightLogRepository.class);
    private final ReportProperties properties =
            new ReportProperties(ZoneId.of("Europe/Kyiv"), "грн", BigDecimal.ONE, 120, 10, 500, 2);
    private final FlightLogCsvExporter exporter = new FlightLogCsvExporter(repository, properties,
            mock(PlatformTransactionManager.class), Clock.fixed(Instant.EPOCH, ZoneId.of("UTC")));
    private final Pilot pilot = Pilot.builder().id(1L).username("ace").build();
    private final Drone drone = Drone.builder().id(1L).name("Nazgul, 5\"").build();

    @Test
    void export_streamsAllPagesWithBomHeaderAndEscaping() throws Exception {
        given(repository.findPageAfter(eq(0L), eq(Limit.of(2))))
                .willReturn(List.of(flight(1L, "Вітер, пориви"), flight(2L, null)));
        given(repository.findPageAfter(eq(2L), eq(Limit.of(2)))).willReturn(List.of(flight(3L, "=HYPERLINK(1)")));
        given(repository.findPageAfter(eq(3L), eq(Limit.of(2)))).willReturn(List.of());
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        long rows = exporter.export(out);

        String csv = out.toString(StandardCharsets.UTF_8);
        assertThat(rows).isEqualTo(3);
        assertThat(csv).startsWith("\uFEFF" + FlightLogCsvExporter.HEADER + "\r\n");
        assertThat(csv.split("\r\n")).hasSize(4);
        assertThat(csv).contains("1,26.11.2026 12:00,Europe/Kyiv,ace,\"Nazgul, 5\"\"\",outdoor,30,\"Вітер, пориви\"");
        assertThat(csv).contains(",30,'=HYPERLINK(1)");
        then(repository).should().findPageAfter(eq(3L), eq(Limit.of(2)));
    }

    @Test
    void cell_neutralizesFormulasAndQuotesSpecialCharacters() {
        assertThat(FlightLogCsvExporter.cell(null)).isEmpty();
        assertThat(FlightLogCsvExporter.cell("plain")).isEqualTo("plain");
        assertThat(FlightLogCsvExporter.cell("+380")).isEqualTo("'+380");
        assertThat(FlightLogCsvExporter.cell("-1")).isEqualTo("'-1");
        assertThat(FlightLogCsvExporter.cell("@cmd")).isEqualTo("'@cmd");
        assertThat(FlightLogCsvExporter.cell("a\nb")).isEqualTo("\"a\nb\"");
    }

    private FlightLog flight(Long id, String notes) {
        FlightLog flight = new FlightLog();
        flight.setId(id);
        flight.setPilot(pilot);
        flight.setDrone(drone);
        flight.setEnvironment("outdoor");
        flight.setDurationMinutes(30);
        flight.setNotes(notes);
        flight.setFlightDate(LocalDateTime.of(2026, 11, 26, 10, 0));
        return flight;
    }
}
