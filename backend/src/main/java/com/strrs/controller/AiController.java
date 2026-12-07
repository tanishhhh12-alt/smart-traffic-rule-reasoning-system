package com.strrs.controller;

import com.strrs.dto.AiDtos.AskRequest;
import com.strrs.dto.AiDtos.ReasoningResponse;
import com.strrs.service.ReasoningService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final ReasoningService reasoningService;

    public AiController(ReasoningService reasoningService) {
        this.reasoningService = reasoningService;
    }

    @PostMapping("/ask")
    public ResponseEntity<ReasoningResponse> ask(@Valid @RequestBody AskRequest request) {
        return ResponseEntity.ok(reasoningService.ask(request.scenario()));
    }
}
