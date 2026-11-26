package com.example.fpvfleet.report;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GeneratedDocumentRepository extends JpaRepository<GeneratedDocument, Long> {

    Optional<GeneratedDocument> findByKey(String key);
}
