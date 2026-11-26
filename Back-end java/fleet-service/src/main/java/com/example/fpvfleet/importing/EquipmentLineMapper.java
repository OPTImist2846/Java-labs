package com.example.fpvfleet.importing;

import org.springframework.batch.infrastructure.item.file.LineMapper;

public class EquipmentLineMapper implements LineMapper<EquipmentCsvRow> {

    static final int COLUMNS = 3;

    @Override
    public EquipmentCsvRow mapLine(String line, int lineNumber) {
        String[] parts = line.split(",", -1);
        if (parts.length != COLUMNS) {
            throw new IllegalArgumentException(
                    "очікується " + COLUMNS + " колонки pilot_username,name,type, отримано " + parts.length);
        }
        return new EquipmentCsvRow(lineNumber, parts[0].trim(), parts[1].trim(), parts[2].trim());
    }
}
