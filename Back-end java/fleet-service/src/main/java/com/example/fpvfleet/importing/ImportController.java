package com.example.fpvfleet.importing;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/imports")
@RequiredArgsConstructor
public class ImportController {

    private final EquipmentImportService importService;

    @PostMapping("/equipment")
    public ResponseEntity<Map<String, Object>> importEquipment(@RequestParam String file,
                                                               @RequestParam(defaultValue = "false") boolean force) {
        long id = importService.start(file, force);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .location(URI.create("/api/v1/imports/" + id))
                .body(Map.of("id", id, "status", "/api/v1/imports/" + id));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ImportStatusDto> status(@PathVariable long id) {
        return ResponseEntity.ok(importService.status(id));
    }
}
