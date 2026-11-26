package com.example.fpvfleet.scheduling;

import com.example.fpvfleet.entity.AuditEntry;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.entity.PilotFlightStats;
import com.example.fpvfleet.repository.AuditEntryRepository;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotFlightStatsRepository;
import com.example.fpvfleet.repository.PilotRepository;
import com.example.fpvfleet.service.AuditRetentionService;
import com.example.fpvfleet.service.FlightStatsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({AuditRetentionService.class, FlightStatsService.class, QuartzSchemaAndIdempotencyIT.FixedClock.class})
class QuartzSchemaAndIdempotencyIT {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PilotRepository pilotRepository;

    @Autowired
    private FlightLogRepository flightLogRepository;

    @Autowired
    private PilotFlightStatsRepository statsRepository;

    @Autowired
    private AuditEntryRepository auditEntryRepository;

    @Autowired
    private FlightStatsService flightStatsService;

    @Autowired
    private AuditRetentionService auditRetentionService;

    @Test
    void liquibase_createsAllQuartzTables() {
        List<String> tables = jdbcTemplate.queryForList(
                "select upper(table_name) from information_schema.tables "
                        + "where table_schema = database() and upper(table_name) like 'QRTZ\\_%' order by 1",
                String.class);

        assertThat(tables).containsExactly(
                "QRTZ_BLOB_TRIGGERS", "QRTZ_CALENDARS", "QRTZ_CRON_TRIGGERS", "QRTZ_FIRED_TRIGGERS",
                "QRTZ_JOB_DETAILS", "QRTZ_LOCKS", "QRTZ_PAUSED_TRIGGER_GRPS", "QRTZ_SCHEDULER_STATE",
                "QRTZ_SIMPLE_TRIGGERS", "QRTZ_SIMPROP_TRIGGERS", "QRTZ_TRIGGERS");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from DATABASECHANGELOG where id = '4'", Integer.class)).isEqualTo(1);
    }

    @Test
    void flightStats_runTwiceInARow_secondRunChangesNothing() {
        Pilot ace = pilotRepository.save(pilot("ace"));
        pilotRepository.save(pilot("rookie"));
        flightLogRepository.save(flight(ace, 20, LocalDateTime.of(2026, 11, 20, 18, 0)));
        flightLogRepository.save(flight(ace, 25, LocalDateTime.of(2026, 11, 25, 9, 30)));
        flightLogRepository.save(flight(ace, 99, LocalDateTime.of(2026, 9, 1, 12, 0)));

        int first = flightStatsService.recalculate(30);
        List<PilotFlightStats> afterFirst = snapshot();
        int second = flightStatsService.recalculate(30);
        List<PilotFlightStats> afterSecond = snapshot();

        assertThat(first).isEqualTo(2);
        assertThat(second).isZero();
        assertThat(afterSecond).usingRecursiveFieldByFieldElementComparatorIgnoringFields("pilot")
                .containsExactlyElementsOf(afterFirst);
        assertThat(afterSecond).filteredOn(stats -> stats.getPilot().getId().equals(ace.getId()))
                .singleElement()
                .satisfies(stats -> {
                    assertThat(stats.getFlights()).isEqualTo(2);
                    assertThat(stats.getTotalMinutes()).isEqualTo(45L);
                });
    }

    @Test
    void auditCleanup_runTwiceInARow_secondRunDeletesNothing() {
        auditEntryRepository.save(audit(LocalDateTime.of(2026, 1, 1, 0, 0)));
        auditEntryRepository.save(audit(LocalDateTime.of(2026, 2, 1, 0, 0)));
        auditEntryRepository.save(audit(LocalDateTime.of(2026, 11, 25, 0, 0)));

        int first = auditRetentionService.purgeOlderThan(90, 1);
        int second = auditRetentionService.purgeOlderThan(90, 1);

        assertThat(first).isEqualTo(2);
        assertThat(second).isZero();
        assertThat(auditEntryRepository.findAll()).singleElement()
                .satisfies(entry -> assertThat(entry.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 11, 25, 0, 0)));
    }

    private List<PilotFlightStats> snapshot() {
        statsRepository.flush();
        return statsRepository.findAll().stream()
                .map(stats -> PilotFlightStats.builder()
                        .id(stats.getId())
                        .pilot(stats.getPilot())
                        .periodDays(stats.getPeriodDays())
                        .windowStart(stats.getWindowStart())
                        .windowEnd(stats.getWindowEnd())
                        .flights(stats.getFlights())
                        .totalMinutes(stats.getTotalMinutes())
                        .calculatedAt(stats.getCalculatedAt())
                        .build())
                .toList();
    }

    private Pilot pilot(String username) {
        return Pilot.builder().username(username).email(username + "@fpv.local").role("PILOT").build();
    }

    private FlightLog flight(Pilot pilot, int minutes, LocalDateTime date) {
        return FlightLog.builder().pilot(pilot).environment("field").durationMinutes(minutes).flightDate(date).build();
    }

    private AuditEntry audit(LocalDateTime occurredAt) {
        return AuditEntry.builder()
                .occurredAt(occurredAt)
                .username("admin")
                .action("CREATE")
                .resourceType("Drone")
                .outcome("SUCCESS")
                .build();
    }

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);
        }
    }
}
