package com.example.fpvfleet.aop;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

import static org.assertj.core.api.Assertions.assertThat;

class EmailMaskerTest {

    @ParameterizedTest
    @CsvSource({
            "ace@fpv.local, a***@fpv.local",
            "rookie.pilot@gmail.com, r***@gmail.com",
            "a@fpv.local, *@fpv.local",
            "@fpv.local, *@fpv.local",
            "not-an-email, ***"
    })
    void mask_variousEmails_hidesLocalPartButKeepsDomain(String email, String expected) {
        String masked = EmailMasker.mask(email);

        assertThat(masked).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullSource
    void mask_null_returnsNull(String email) {
        assertThat(EmailMasker.mask(email)).isNull();
    }
}
