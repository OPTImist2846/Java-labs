package com.example.fpvfleet.report;

import java.util.List;

public record DroneListDocument(String title, String generatedAt, String timeZone, int total, List<DroneListRow> rows) {
}
