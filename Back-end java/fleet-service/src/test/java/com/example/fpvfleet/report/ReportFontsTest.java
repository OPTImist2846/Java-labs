package com.example.fpvfleet.report;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportFontsTest {

    @Test
    void bundledFonts_supportCyrillic() {
        assertThat(new ReportFonts().fonts()).containsOnlyKeys(400, 700)
                .allSatisfy((weight, bytes) -> assertThat(bytes).hasSizeGreaterThan(100_000));
    }

    @Test
    void missingFont_failsStartup() {
        assertThatThrownBy(() -> new ReportFonts(Map.of(400, "reports/fonts/absent.ttf")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("не знайдено");
    }

    @Test
    void corruptedFont_failsStartup() {
        assertThatThrownBy(() -> new ReportFonts(Map.of(400, "reports/fonts/LICENSE")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("пошкоджено");
    }
}
