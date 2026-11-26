package com.example.fpvfleet.dto;

import com.example.fpvfleet.aop.Identifiable;
import lombok.Data;

@Data
public class EquipmentDto implements Identifiable {
    private Long id;
    private String name;
    private String type;
    private Long pilotId;
}