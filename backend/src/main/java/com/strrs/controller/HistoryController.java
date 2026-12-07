package com.strrs.controller;

import com.strrs.dto.AiDtos.HistoryItem;
import com.strrs.dto.AiDtos.ReasoningResponse;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.service.HistoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<HistoryItem>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(historyService.list(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReasoningResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(historyService.get(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        historyService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> clear() {
        historyService.clear();
        return ResponseEntity.noContent().build();
    }
}
