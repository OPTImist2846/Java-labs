package com.example.fpvfleet.importing;

import com.example.fpvfleet.entity.Equipment;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.repository.EquipmentRepository;
import com.example.fpvfleet.repository.PilotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class EquipmentImportProcessorTest {

    private final PilotRepository pilots = mock(PilotRepository.class);
    private final EquipmentRepository equipment = mock(EquipmentRepository.class);
    private final EquipmentImportProcessor processor = new EquipmentImportProcessor(pilots, equipment);
    private final Pilot pilot = Pilot.builder().id(4L).username("ace").email("ace@fpv.local").role("PILOT").build();

    @BeforeEach
    void setUp() {
        given(pilots.findByUsername("ace")).willReturn(Optional.of(pilot));
        given(equipment.findByPilotIdAndName(4L, "TX16S")).willReturn(Optional.empty());
    }

    @Test
    void newItem_isCreatedForPilot() {
        Equipment result = processor.process(new EquipmentCsvRow(2, "ace", "TX16S", "RADIO"));

        assertThat(result.getId()).isNull();
        assertThat(result.getName()).isEqualTo("TX16S");
        assertThat(result.getType()).isEqualTo("RADIO");
        assertThat(result.getPilot()).isSameAs(pilot);
    }

    @Test
    void existingItemWithOtherType_isUpdated() {
        Equipment stored = Equipment.builder().id(9L).name("TX16S").type("RADIO").pilot(pilot).build();
        given(equipment.findByPilotIdAndName(4L, "TX16S")).willReturn(Optional.of(stored));

        Equipment result = processor.process(new EquipmentCsvRow(2, "ace", "TX16S", "RADIO_ELRS"));

        assertThat(result).isSameAs(stored);
        assertThat(result.getType()).isEqualTo("RADIO_ELRS");
    }

    @Test
    void unchangedItem_isFilteredOut() {
        Equipment stored = Equipment.builder().id(9L).name("TX16S").type("RADIO").pilot(pilot).build();
        given(equipment.findByPilotIdAndName(4L, "TX16S")).willReturn(Optional.of(stored));

        assertThat(processor.process(new EquipmentCsvRow(2, "ace", "TX16S", "RADIO"))).isNull();
    }

    @Test
    void unknownPilot_isValidationErrorWithLineNumber() {
        assertThatThrownBy(() -> processor.process(new EquipmentCsvRow(5, "ghost", "TX16S", "RADIO")))
                .isInstanceOfSatisfying(ImportValidationException.class, error -> {
                    assertThat(error.getLineNumber()).isEqualTo(5);
                    assertThat(error.getReason()).contains("ghost");
                    assertThat(error.getMessage()).startsWith("Рядок 5");
                });
    }

    @Test
    void blankOrTooLongValues_areRejected() {
        assertThatThrownBy(() -> processor.process(new EquipmentCsvRow(2, "", "TX16S", "RADIO")))
                .isInstanceOf(ImportValidationException.class).hasMessageContaining("пілота");
        assertThatThrownBy(() -> processor.process(new EquipmentCsvRow(3, "ace", "", "RADIO")))
                .isInstanceOf(ImportValidationException.class).hasMessageContaining("назва");
        assertThatThrownBy(() -> processor.process(new EquipmentCsvRow(4, "ace", "x".repeat(256), "RADIO")))
                .isInstanceOf(ImportValidationException.class).hasMessageContaining("назва");
        assertThatThrownBy(() -> processor.process(new EquipmentCsvRow(5, "ace", "TX16S", "")))
                .isInstanceOf(ImportValidationException.class).hasMessageContaining("тип");
    }
}
