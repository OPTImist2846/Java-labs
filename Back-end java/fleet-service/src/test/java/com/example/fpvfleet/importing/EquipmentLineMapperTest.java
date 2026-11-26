package com.example.fpvfleet.importing;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EquipmentLineMapperTest {

    private final EquipmentLineMapper mapper = new EquipmentLineMapper();

    @Test
    void mapsColumnsAndKeepsLineNumber() {
        EquipmentCsvRow row = mapper.mapLine(" pilot , TX16S , RADIO ", 7);

        assertThat(row).isEqualTo(new EquipmentCsvRow(7, "pilot", "TX16S", "RADIO"));
    }

    @Test
    void emptyColumnsAreKeptForValidation() {
        assertThat(mapper.mapLine("pilot,,RADIO", 3).name()).isEmpty();
    }

    @Test
    void wrongNumberOfColumns_isRejected() {
        assertThatThrownBy(() -> mapper.mapLine("only one column", 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("отримано 1");
        assertThatThrownBy(() -> mapper.mapLine("a,b,c,d", 2)).hasMessageContaining("отримано 4");
    }
}
