package com.example.fpvfleet.dto;

import com.example.fpvfleet.aop.Identifiable;
import lombok.Data;

@Data
public class DroneDto implements Identifiable {
    private Long id;
    private String name;
    private String frameSize;
    private Long pilotId;
}