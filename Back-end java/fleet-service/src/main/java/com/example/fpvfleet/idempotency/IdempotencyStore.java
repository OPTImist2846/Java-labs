package com.example.fpvfleet.idempotency;

import java.util.Optional;

public interface IdempotencyStore {

    Optional<StoredResponse> find(String username, String key);

    boolean reserve(String username, String key, String requestHash);

    void complete(String username, String key, int status, String contentType, String body);

    void release(String username, String key);
}
