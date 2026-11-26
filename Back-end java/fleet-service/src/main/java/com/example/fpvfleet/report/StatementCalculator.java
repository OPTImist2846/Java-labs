package com.example.fpvfleet.report;

import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StatementCalculator {

    static final Locale UKRAINIAN = Locale.forLanguageTag("uk-UA");
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ReportProperties properties;
    private final Clock clock;

    public StatementCalculator(ReportProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    public StatementDocument build(String title, String number, Pilot pilot, LocalDate from, LocalDate to,
                                   List<FlightLog> flights) {
        List<StatementLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int minutes = 0;
        for (FlightLog flight : flights) {
            int duration = flight.getDurationMinutes() == null ? 0 : flight.getDurationMinutes();
            BigDecimal amount = properties.ratePerMinute().multiply(BigDecimal.valueOf(duration));
            subtotal = subtotal.add(amount);
            minutes += duration;
            lines.add(new StatementLine(lines.size() + 1, localTime(flight), droneName(flight),
                    flight.getEnvironment(), duration, money(amount)));
        }
        boolean discounted = properties.discountPercent() > 0 && minutes >= properties.discountThresholdMinutes()
                && minutes > 0;
        BigDecimal discount = discounted
                ? subtotal.multiply(BigDecimal.valueOf(properties.discountPercent()))
                .divide(HUNDRED, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        String discountLabel = discounted
                ? "Знижка " + properties.discountPercent() + "% (від " + properties.discountThresholdMinutes() + " хв)"
                : "Знижка";
        return new StatementDocument(
                number,
                title,
                pilot.getUsername(),
                pilot.getEmail(),
                DATE.format(from) + " – " + DATE.format(to),
                DATE_TIME.format(clock.instant().atZone(properties.timeZone())),
                properties.timeZone().getId(),
                money(properties.ratePerMinute()) + " за хвилину",
                List.copyOf(lines),
                lines.size(),
                minutes,
                money(subtotal),
                discountLabel,
                discount.signum() == 0 ? money(BigDecimal.ZERO) : "−" + money(discount),
                money(subtotal.subtract(discount)));
    }

    static ZonedDateTime toReportZone(LocalDateTime stored, Clock clock, ReportProperties properties) {
        return stored.atZone(clock.getZone()).withZoneSameInstant(properties.timeZone());
    }

    static LocalDateTime toStorage(LocalDate day, Clock clock, ReportProperties properties) {
        return day.atStartOfDay(properties.timeZone()).withZoneSameInstant(clock.getZone()).toLocalDateTime();
    }

    static String droneName(FlightLog flight) {
        return flight.getDrone() == null ? "—" : flight.getDrone().getName();
    }

    String localTime(FlightLog flight) {
        return DATE_TIME.format(toReportZone(flight.getFlightDate(), clock, properties));
    }

    String money(BigDecimal value) {
        NumberFormat format = NumberFormat.getNumberInstance(UKRAINIAN);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value) + " " + properties.currency();
    }
}
