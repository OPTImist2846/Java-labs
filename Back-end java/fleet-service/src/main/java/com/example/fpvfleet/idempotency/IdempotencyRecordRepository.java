package com.example.fpvfleet.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByUsernameAndIdempotencyKey(String username, String idempotencyKey);

    void deleteByUsernameAndIdempotencyKey(String username, String idempotencyKey);
}
