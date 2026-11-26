package com.example.fpvmaintenance.reminder;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "scheduled_task_runs")
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduledTaskRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String taskName;

    @Column(nullable = false, length = 100)
    private String instanceId;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    @Column(nullable = false)
    private Integer dueDrones;
}
