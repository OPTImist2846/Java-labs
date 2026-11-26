package com.example.fpvfleet.report;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfRendererTest {

    private static final ReportFonts FONTS = new ReportFonts();
    private final PdfRenderer renderer = new PdfRenderer(FONTS);

    @Test
    void statement_isRenderedWithReadableCyrillicText() throws Exception {
        StatementDocument document = new StatementDocument("ST-1", "Виписка польотів", "Ілля", "illia@fpv.local",
                "01.10.2026 – 31.10.2026", "26.11.2026 22:00", "Europe/Kyiv", "2,50 грн за хвилину",
                List.of(new StatementLine(1, "03.10.2026 10:30", "Їжак <FPV> & Co", "outdoor", 45, "112,50 грн")),
                1, 45, "112,50 грн", "Знижка", "0,00 грн", "112,50 грн");

        byte[] pdf = renderer.render(ReportService.STATEMENT_TEMPLATE, document);

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        String text = text(pdf);
        assertThat(text).contains("Виписка польотів № ST-1", "Ілля", "Їжак <FPV> & Co", "До сплати", "Сторінка 1 з 1");
    }

    @Test
    void longList_hasPageNumbersAndRepeatedHeaderOnEveryPage() throws Exception {
        List<DroneListRow> rows = new ArrayList<>();
        for (int i = 1; i <= 150; i++) {
            rows.add(new DroneListRow(i, (long) i, "Дрон " + i, "5\"", "пілот" + i, "admin", "26.11.2026 10:00"));
        }

        byte[] pdf = renderer.render(ReportService.DRONES_TEMPLATE,
                new DroneListDocument("Реєстр дронів", "26.11.2026 22:00", "Europe/Kyiv", rows.size(), rows));

        try (PDDocument document = Loader.loadPDF(pdf)) {
            int pages = document.getNumberOfPages();
            assertThat(pages).isGreaterThan(2);
            for (int page = 1; page <= pages; page++) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(document);
                assertThat(text).as("page " + page).contains("Створив", "Сторінка " + page + " з " + pages);
            }
        }
    }

    @Test
    void templateError_throwsInsteadOfReturningPartialDocument() {
        assertThatThrownBy(() -> renderer.render(ReportService.STATEMENT_TEMPLATE, new Object()))
                .isInstanceOf(ReportGenerationException.class)
                .hasMessageContaining("шаблоном");
        assertThatThrownBy(() -> renderer.render("missing.ftlh", new Object()))
                .isInstanceOf(ReportGenerationException.class);
    }

    @Test
    void renderingError_isReportedAsGenerationFailure() {
        PdfRenderer broken = new PdfRenderer(FONTS, "/reports/broken");

        assertThatThrownBy(() -> broken.render("not-xml.ftlh", new Object()))
                .isInstanceOf(ReportGenerationException.class)
                .hasMessageContaining("PDF");
    }

    static String text(byte[] pdf) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(document);
        }
    }
}
