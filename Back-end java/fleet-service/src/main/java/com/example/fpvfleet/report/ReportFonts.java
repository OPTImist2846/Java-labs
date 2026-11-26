package com.example.fpvfleet.report;

import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Component
public class ReportFonts {

    public static final String FAMILY = "DejaVu Sans";
    static final String SAMPLE = "Звіт пілота: ЇїІіЄєҐґ, №";
    static final Map<Integer, String> FILES = Map.of(
            400, "reports/fonts/DejaVuSans.ttf",
            700, "reports/fonts/DejaVuSans-Bold.ttf");

    private final Map<Integer, byte[]> fonts = new LinkedHashMap<>();

    public ReportFonts() {
        this(FILES);
    }

    ReportFonts(Map<Integer, String> files) {
        files.forEach((weight, path) -> fonts.put(weight, load(path)));
        log.info("Шрифт {} для PDF завантажено ({} накреслення), кирилиця підтримується", FAMILY, fonts.size());
    }

    public Map<Integer, byte[]> fonts() {
        return Map.copyOf(fonts);
    }

    static byte[] load(String path) {
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new IllegalStateException("Шрифт для PDF не знайдено: " + path);
        }
        try (InputStream in = resource.getInputStream()) {
            byte[] bytes = in.readAllBytes();
            Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
            int missing = font.canDisplayUpTo(SAMPLE);
            if (missing >= 0) {
                throw new IllegalStateException("Шрифт " + path + " не містить символу '" + SAMPLE.charAt(missing) + "'");
            }
            return bytes;
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("Шрифт для PDF пошкоджено: " + path, e);
        }
    }
}
