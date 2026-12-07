package com.strrs.service;

import com.strrs.dto.AdminDtos.FeedbackRequest;
import com.strrs.dto.AdminDtos.FeedbackView;
import com.strrs.dto.CommonDtos.PageResponse;
import com.strrs.entity.AiQueryHistory;
import com.strrs.entity.Feedback;
import com.strrs.entity.User;
import com.strrs.exception.ResourceNotFoundException;
import com.strrs.repository.AiQueryHistoryRepository;
import com.strrs.repository.FeedbackRepository;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final AiQueryHistoryRepository historyRepository;
    private final CurrentUserService currentUserService;

    public FeedbackService(FeedbackRepository feedbackRepository,
                           AiQueryHistoryRepository historyRepository,
                           CurrentUserService currentUserService) {
        this.feedbackRepository = feedbackRepository;
        this.historyRepository = historyRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public FeedbackView submit(FeedbackRequest request) {
        User user = currentUserService.requireUser();
        AiQueryHistory query = null;
        if (request.queryId() != null) {
            query = historyRepository.findById(request.queryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Query not found"));
            if (!query.getUser().getId().equals(user.getId())) {
                throw new ResourceNotFoundException("Query not found");
            }
        }
        Feedback feedback = new Feedback();
        feedback.setUser(user);
        feedback.setQuery(query);
        feedback.setRating(request.rating());
        feedback.setIsHelpful(request.isHelpful());
        feedback.setComment(request.comment() == null ? null : request.comment().trim());
        return toView(feedbackRepository.save(feedback));
    }

    @Transactional
    public PageResponse<FeedbackView> list(int page, int size) {
        Page<Feedback> result = feedbackRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(0, page), Math.max(1, Math.min(50, size))));
        return new PageResponse<>(
                result.getContent().stream().map(this::toView).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    public FeedbackView toView(Feedback feedback) {
        AiQueryHistory query = feedback.getQuery();
        return new FeedbackView(
                feedback.getId(),
                feedback.getUser().getId(),
                feedback.getUser().getName(),
                query == null ? null : query.getId(),
                query == null ? null : query.getScenarioText(),
                feedback.getRating(),
                feedback.getIsHelpful(),
                feedback.getComment(),
                feedback.getCreatedAt()
        );
    }
}
