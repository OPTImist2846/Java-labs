package com.example.fpvfleet.importing;

import com.example.fpvfleet.entity.Equipment;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.repository.EquipmentRepository;
import com.example.fpvfleet.repository.PilotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.infrastructure.item.ItemProcessor;

import java.util.Optional;

@RequiredArgsConstructor
public class EquipmentImportProcessor implements ItemProcessor<EquipmentCsvRow, Equipment> {

    static final int MAX_LENGTH = 255;

    private final PilotRepository pilotRepository;
    private final EquipmentRepository equipmentRepository;

    @Override
    public Equipment process(EquipmentCsvRow row) {
        if (row.pilotUsername().isEmpty()) {
            throw new ImportValidationException(row.lineNumber(), "не вказано пілота");
        }
        if (row.name().isEmpty() || row.name().length() > MAX_LENGTH) {
            throw new ImportValidationException(row.lineNumber(), "назва порожня або довша за " + MAX_LENGTH);
        }
        String type = row.type();
        if (type.isEmpty() || type.length() > MAX_LENGTH) {
            throw new ImportValidationException(row.lineNumber(), "тип порожній або довший за " + MAX_LENGTH);
        }
        Pilot pilot = pilotRepository.findByUsername(row.pilotUsername())
                .orElseThrow(() -> new ImportValidationException(
                        row.lineNumber(), "пілота '" + row.pilotUsername() + "' не знайдено"));

        Optional<Equipment> existing = equipmentRepository.findByPilotIdAndName(pilot.getId(), row.name());
        if (existing.isEmpty()) {
            return Equipment.builder().name(row.name()).type(type).pilot(pilot).build();
        }
        Equipment equipment = existing.get();
        if (equipment.getType().equals(type)) {
            return null;
        }
        equipment.setType(type);
        return equipment;
    }
}
