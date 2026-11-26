package com.example.fpvfleet.idempotency;

public record StoredResponse(String requestHash, boolean completed, int status, String contentType, String body) {
}
