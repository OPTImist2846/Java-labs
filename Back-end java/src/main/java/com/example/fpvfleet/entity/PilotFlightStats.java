package com.example.fpvfleet.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "pilot_flight_stats")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PilotFlightStats {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pilot_id", nullable = false)
    @ToString.Exclude
    private Pilot pilot;

    @Column(nullable = false)
    private Integer periodDays;

    @Column(nullable = false)
    private LocalDate windowStart;

    @Column(nullable = false)
    private LocalDate windowEnd;

    @Column(nullable = false)
    private Integer flights;

    @Column(name = "total_minutes", nullable = false)
    private Long totalMinutes;

    @Column(nullable = false)
    private LocalDateTime calculatedAt;
}
