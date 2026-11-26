package com.example.fpvfleet.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/history")
@RequiredArgsConstructor
public class HistoryController {

    private final HistoryService historyService;

    @GetMapping("/{entityType}/{id}")
    public ResponseEntity<List<RevisionDto>> getHistory(@PathVariable String entityType, @PathVariable Long id) {
        return ResponseEntity.ok(historyService.getHistory(entityType, id));
    }
}
