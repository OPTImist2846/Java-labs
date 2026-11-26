package com.example.fpvfleet.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class JpaIdempotencyStore implements IdempotencyStore {

    private final IdempotencyRecordRepository repository;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public Optional<StoredResponse> find(String username, String key) {
        return repository.findByUsernameAndIdempotencyKey(username, key)
                .map(record -> new StoredResponse(
                        record.getRequestHash(),
                        record.getState() == IdempotencyRecord.State.COMPLETED,
                        record.getResponseStatus() == null ? 0 : record.getResponseStatus(),
                        record.getContentType(),
                        record.getResponseBody()));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean reserve(String username, String key, String requestHash) {
        try {
            repository.saveAndFlush(IdempotencyRecord.builder()
                    .username(username)
                    .idempotencyKey(key)
                    .requestHash(requestHash)
                    .state(IdempotencyRecord.State.IN_PROGRESS)
                    .createdAt(LocalDateTime.now(clock))
                    .build());
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(String username, String key, int status, String contentType, String body) {
        repository.findByUsernameAndIdempotencyKey(username, key).ifPresent(record -> {
            record.setState(IdempotencyRecord.State.COMPLETED);
            record.setResponseStatus(status);
            record.setContentType(contentType);
            record.setResponseBody(body);
            record.setCompletedAt(LocalDateTime.now(clock));
        });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String username, String key) {
        repository.deleteByUsernameAndIdempotencyKey(username, key);
    }
}
