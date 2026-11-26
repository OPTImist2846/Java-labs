package com.example.fpvmaintenance.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "drone_maintenance")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DroneMaintenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long droneId;

    @Column(nullable = false)
    private String droneName;

    private Long pilotId;

    @Column(nullable = false)
    @Builder.Default
    private Long totalFlightMinutes = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long minutesSinceService = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Integer flightsSinceService = 0;

    private LocalDateTime lastServicedAt;

    @Column(nullable = false)
    private LocalDateTime registeredAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private MaintenanceState state = MaintenanceState.ACTIVE;
}
