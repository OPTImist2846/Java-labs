package com.example.fpvfleet.importing;

import com.example.fpvfleet.entity.Equipment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.listener.SkipListener;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;

@Slf4j
public class ImportSkipLogger implements SkipListener<EquipmentCsvRow, Equipment> {

    @Override
    public void onSkipInRead(Throwable error) {
        if (error instanceof FlatFileParseException parse) {
            String reason = parse.getCause() == null ? parse.getMessage() : parse.getCause().getMessage();
            log.warn("Імпорт: пропущено рядок {} ({}): {}", parse.getLineNumber(), parse.getInput(), reason);
        } else {
            log.warn("Імпорт: пропущено запис під час читання: {}", error.getMessage());
        }
    }

    @Override
    public void onSkipInProcess(EquipmentCsvRow row, Throwable error) {
        log.warn("Імпорт: пропущено рядок {}: {}", row.lineNumber(), reason(error));
    }

    static String reason(Throwable error) {
        if (error instanceof ImportValidationException validation) {
            return validation.getReason();
        }
        return error.getMessage();
    }

    @Override
    public void onSkipInWrite(Equipment item, Throwable error) {
        log.warn("Імпорт: не вдалося записати спорядження '{}': {}", item.getName(), error.getMessage());
    }
}
