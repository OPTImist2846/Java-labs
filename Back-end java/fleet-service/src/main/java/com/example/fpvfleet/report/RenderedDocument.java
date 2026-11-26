package com.example.fpvfleet.report;

public record RenderedDocument(String fileName, byte[] content, String sha256, boolean stored) {
}
