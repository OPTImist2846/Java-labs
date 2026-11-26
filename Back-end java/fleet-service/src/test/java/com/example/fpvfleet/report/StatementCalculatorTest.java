package com.example.fpvfleet.report;

import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StatementCalculatorTest {

    static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");
    static final ReportProperties PROPERTIES =
            new ReportProperties(KYIV, "грн", new BigDecimal("2.50"), 120, 10, 500, 500);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T20:00:00Z"), ZoneId.of("UTC"));
    private final StatementCalculator calculator = new StatementCalculator(PROPERTIES, clock);
    private final Pilot pilot = Pilot.builder().id(1L).username("ace").email("ace@fpv.local").role("PILOT").build();
    private final Drone drone = Drone.builder().id(2L).name("Nazgul").pilot(pilot).build();

    @Test
    void amountsTotalsAndZoneAreComputedInJava() {
        StatementDocument document = calculator.build("Виписка", "ST-1", pilot,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                List.of(flight(45, LocalDateTime.of(2026, 10, 3, 7, 30), drone),
                        flight(35, LocalDateTime.of(2026, 10, 31, 22, 30), null)));

        assertThat(document.lines()).extracting(StatementLine::date)
                .containsExactly("03.10.2026 10:30", "01.11.2026 00:30");
        assertThat(document.lines()).extracting(StatementLine::drone).containsExactly("Nazgul", "—");
        assertThat(document.lines().get(0).amount()).isEqualTo("112,50 грн");
        assertThat(document.totalMinutes()).isEqualTo(80);
        assertThat(document.subtotal()).isEqualTo("200,00 грн");
        assertThat(document.discount()).isEqualTo("0,00 грн");
        assertThat(document.total()).isEqualTo("200,00 грн");
        assertThat(document.issuedAt()).isEqualTo("26.11.2026 22:00");
        assertThat(document.period()).isEqualTo("01.10.2026 – 31.10.2026");
    }

    @Test
    void discount_appliesFromThresholdAndIsRounded() {
        StatementDocument document = calculator.build("Виписка", "ST-2", pilot,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                List.of(flight(61, LocalDateTime.of(2026, 10, 3, 7, 30), drone),
                        flight(59, LocalDateTime.of(2026, 10, 4, 7, 30), drone),
                        flight(1, LocalDateTime.of(2026, 10, 5, 7, 30), drone)));

        assertThat(document.subtotal()).isEqualTo("302,50 грн");
        assertThat(document.discountLabel()).contains("10%");
        assertThat(document.discount()).isEqualTo("−30,25 грн");
        assertThat(document.total()).isEqualTo("272,25 грн");
    }

    @Test
    void emptyPeriod_hasZeroTotals() {
        StatementDocument document = calculator.build("Виписка", "ST-3", pilot,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), List.of());

        assertThat(document.lines()).isEmpty();
        assertThat(document.total()).isEqualTo("0,00 грн");
        assertThat(document.discountLabel()).isEqualTo("Знижка");
    }

    @Test
    void storageBoundaries_followReportZone() {
        assertThat(StatementCalculator.toStorage(LocalDate.of(2026, 11, 1), clock, PROPERTIES))
                .isEqualTo(LocalDateTime.of(2026, 10, 31, 22, 0));
        assertThat(StatementCalculator.toStorage(LocalDate.of(2026, 7, 1), clock, PROPERTIES))
                .isEqualTo(LocalDateTime.of(2026, 6, 30, 21, 0));
    }

    @Test
    void properties_haveDefaults() {
        ReportProperties defaults = new ReportProperties(null, null, null, 0, 0, 0, 0);

        assertThat(defaults.timeZone()).isEqualTo(KYIV);
        assertThat(defaults.currency()).isEqualTo("грн");
        assertThat(defaults.ratePerMinute()).isEqualByComparingTo("2.50");
        assertThat(defaults.maxRows()).isEqualTo(500);
        assertThat(defaults.csvPageSize()).isEqualTo(500);
    }

    static FlightLog flight(int minutes, LocalDateTime utc, Drone drone) {
        FlightLog flight = new FlightLog();
        flight.setDurationMinutes(minutes);
        flight.setFlightDate(utc);
        flight.setEnvironment("outdoor");
        flight.setDrone(drone);
        return flight;
    }
}
