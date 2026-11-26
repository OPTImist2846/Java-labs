package com.example.fpvfleet.report;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import freemarker.template.Configuration;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Component
public class PdfRenderer {

    static final String TEMPLATES = "/reports/templates";

    private final Configuration freemarker;
    private final ReportFonts fonts;

    @Autowired
    public PdfRenderer(ReportFonts fonts) {
        this(fonts, TEMPLATES);
    }

    PdfRenderer(ReportFonts fonts, String templatesPath) {
        this.fonts = fonts;
        this.freemarker = new Configuration(Configuration.VERSION_2_3_33);
        freemarker.setClassForTemplateLoading(PdfRenderer.class, templatesPath);
        freemarker.setDefaultEncoding(StandardCharsets.UTF_8.name());
        freemarker.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        freemarker.setLogTemplateExceptions(false);
        freemarker.setWrapUncheckedExceptions(true);
        freemarker.setFallbackOnNullLoopVariable(false);
    }

    public byte[] render(String template, Object document) {
        String html = html(template, document);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            fonts.fonts().forEach((weight, bytes) -> builder.useFont(() -> new ByteArrayInputStream(bytes),
                    ReportFonts.FAMILY, weight, BaseRendererBuilder.FontStyle.NORMAL, true));
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (Exception e) {
            log.error("Не вдалося відрендерити PDF за шаблоном {}: {}", template, e.getMessage());
            throw new ReportGenerationException("Не вдалося сформувати PDF-документ", e);
        }
    }

    String html(String template, Object document) {
        try {
            StringWriter writer = new StringWriter();
            freemarker.getTemplate(template).process(Map.of("doc", document), writer);
            return writer.toString();
        } catch (IOException | TemplateException e) {
            log.error("Помилка шаблону {}: {}", template, e.getMessage());
            throw new ReportGenerationException("Не вдалося сформувати документ за шаблоном " + template, e);
        }
    }
}
