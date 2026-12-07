package com.strrs.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.strrs.dto.AiDtos.HistoryItem;
import com.strrs.dto.AiDtos.ReasoningResponse;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.AiQueryHistory;
import com.strrs.entity.User;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.AiQueryHistoryRepository;
import com.strrs.repository.FeedbackRepository;
import com.strrs.repository.QueryRuleMapRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class HistoryService {

    private final AiQueryHistoryRepository historyRepository;
    private final QueryRuleMapRepository queryRuleMapRepository;
    private final FeedbackRepository feedbackRepository;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    public HistoryService(AiQueryHistoryRepository historyRepository,
                          QueryRuleMapRepository queryRuleMapRepository,
                          FeedbackRepository feedbackRepository,
                          CurrentUserService currentUserService,
                          ObjectMapper objectMapper) {
        this.historyRepository = historyRepository;
        this.queryRuleMapRepository = queryRuleMapRepository;
        this.feedbackRepository = feedbackRepository;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    public PageResponse<HistoryItem> list(int page, int size) {
        User user = currentUserService.requireUser();
        Page<AiQueryHistory> result = historyRepository.findByUserIdOrderByCreatedAtDesc(
                user.getId(), PageRequest.of(Math.max(page, 0), clamp(size)));
        return new PageResponse<>(
                result.getContent().stream().map(this::toItem).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional
    public ReasoningResponse get(Long id) {
        User user = currentUserService.requireUser();
        AiQueryHistory history = historyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Query history entry not found"));
        if (!history.getUser().getId().equals(user.getId()) && !currentUserService.isAdmin()) {
            throw new ResourceNotFoundException("Query history entry not found");
        }
        try {
            return objectMapper.readValue(history.getResponseJson(), ReasoningResponse.class);
        } catch (Exception ex) {
            throw new IllegalStateException("Stored reasoning response could not be read", ex);
        }
    }

    @Transactional
    public void delete(Long id) {
        User user = currentUserService.requireUser();
        AiQueryHistory history = historyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Query history entry not found"));
        boolean owner = history.getUser().getId().equals(user.getId());
        if (!owner && !currentUserService.isAdmin()) {
            throw new ResourceNotFoundException("Query history entry not found");
        }
        // The MySQL schema cascades these rows automatically. The H2 dev schema
        // generated from the entities does not, so remove them explicitly to keep
        // deletion behaviour identical on both databases.
        feedbackRepository.detachFromQuery(id);
        queryRuleMapRepository.deleteAllByQueryId(id);
        historyRepository.delete(history);
    }

    @Transactional
    public void clear() {
        User user = currentUserService.requireUser();
        feedbackRepository.detachFromUserQueries(user.getId());
        queryRuleMapRepository.deleteAllByUserId(user.getId());
        historyRepository.deleteByUserId(user.getId());
    }

    private HistoryItem toItem(AiQueryHistory history) {
        String category = null;
        String vehicleType = null;
        try {
            JsonNode root = objectMapper.readTree(history.getResponseJson());
            JsonNode facts = root.path("facts");
            category = textOrNull(facts, "primaryCategory");
            vehicleType = textOrNull(facts, "vehicleType");
        } catch (Exception ignored) {
            // History remains usable even if an older payload cannot be parsed for display hints.
        }
        return new HistoryItem(
                history.getId(),
                history.getScenarioText(),
                history.getVerdict().name(),
                history.getConfidenceScore() == null ? 0 : history.getConfidenceScore().doubleValue(),
                category,
                vehicleType,
                history.getModelName(),
                history.getLatencyMs() == null ? 0 : history.getLatencyMs(),
                history.getCreatedAt()
        );
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() || value.asText().isBlank() ? null : value.asText();
    }

    private int clamp(int size) {
        return Math.max(1, Math.min(50, size));
    }
}
