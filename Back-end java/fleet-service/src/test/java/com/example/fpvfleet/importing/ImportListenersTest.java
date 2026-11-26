package com.example.fpvfleet.importing;

import com.example.fpvfleet.audit.CurrentAuditor;
import com.example.fpvfleet.entity.Equipment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class ImportListenersTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void identityListener_setsImportUserForStepAndClearsAfter() {
        ImportIdentityListener listener = new ImportIdentityListener();
        StepExecution step = mock(StepExecution.class);
        given(step.getExitStatus()).willReturn(ExitStatus.COMPLETED);

        listener.beforeStep(step);
        assertThat(CurrentAuditor.resolve()).isEqualTo(ImportIdentityListener.IMPORT_USER);

        assertThat(listener.afterStep(step)).isEqualTo(ExitStatus.COMPLETED);
        assertThat(CurrentAuditor.resolve()).isEqualTo(CurrentAuditor.SYSTEM);
    }

    @Test
    void skipLogger_handlesAllSkipKinds() {
        ImportSkipLogger logger = new ImportSkipLogger();

        assertThatCode(() -> {
            logger.onSkipInRead(new FlatFileParseException("bad", new IllegalArgumentException("колонки"), "x", 3));
            logger.onSkipInRead(new FlatFileParseException("bad", "x", 4));
            logger.onSkipInRead(new IllegalStateException("other"));
            logger.onSkipInProcess(new EquipmentCsvRow(5, "a", "b", "c"), new ImportValidationException(5, "нема"));
            logger.onSkipInWrite(Equipment.builder().name("TX16S").build(), new IllegalStateException("db"));
        }).doesNotThrowAnyException();
        assertThat(ImportSkipLogger.reason(new ImportValidationException(5, "нема"))).isEqualTo("нема");
        assertThat(ImportSkipLogger.reason(new IllegalStateException("db"))).isEqualTo("db");
    }

    @Test
    void properties_haveSafeDefaults() {
        ImportProperties defaults = new ImportProperties(" ", 0, -1);

        assertThat(defaults.directory()).isEqualTo("imports");
        assertThat(defaults.chunkSize()).isEqualTo(5);
        assertThat(defaults.skipLimit()).isZero();
        assertThat(new ImportProperties("in", 50, 3)).isEqualTo(new ImportProperties("in", 50, 3));
    }
}
