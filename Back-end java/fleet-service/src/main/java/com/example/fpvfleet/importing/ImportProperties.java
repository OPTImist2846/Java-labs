package com.example.fpvfleet.importing;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleet.import")
public record ImportProperties(String directory, int chunkSize, int skipLimit) {

    public ImportProperties {
        if (directory == null || directory.isBlank()) {
            directory = "imports";
        }
        if (chunkSize <= 0) {
            chunkSize = 5;
        }
        if (skipLimit < 0) {
            skipLimit = 0;
        }
    }
}
