package com.example.fpvfleet.report;

public record DroneListRow(int number, Long id, String name, String frameSize, String pilot,
                           String createdBy, String createdAt) {
}
