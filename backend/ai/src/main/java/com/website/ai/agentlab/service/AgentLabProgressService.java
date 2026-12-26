package com.website.ai.agentlab.service;

import com.website.ai.agentlab.dto.AgentLabExerciseRequest;
import com.website.ai.agentlab.dto.AgentLabProgressVO;
import com.website.ai.agentlab.entity.AgentLabLessonProgress;
import com.website.ai.agentlab.repository.AgentLabLessonProgressRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AgentLabProgressService {
    private final AgentLabLessonProgressRepository repository;
    public AgentLabProgressService(AgentLabLessonProgressRepository repository) { this.repository = repository; }
    public List<AgentLabProgressVO> list(Long userId) {
        return repository.findByUserIdOrderByUpdatedAtDesc(userId).stream().map(AgentLabProgressVO::from).toList();
    }
    public AgentLabProgressVO submit(Long userId, String lessonId, AgentLabExerciseRequest request) {
        AgentLabLessonProgress progress = repository.findByUserIdAndLessonId(userId, lessonId)
                .orElseGet(AgentLabLessonProgress::new);
        progress.setUserId(userId);
        progress.setLessonId(lessonId);
        progress.setLastAnswer(request.answer().trim());
        int score = grade(request);
        progress.setScore(Math.max(progress.getScore(), score));
        progress.setCompleted(progress.getScore() >= 70);
        return AgentLabProgressVO.from(repository.save(progress));
    }
    private int grade(AgentLabExerciseRequest request) {
        String answer = request.answer().toLowerCase();
        int score = 30;
        if (answer.contains("chatclient")) score += 20;
        if (answer.contains("spring ai") || answer.contains("springai")) score += 20;
        if (answer.contains("advisor") || answer.contains("vectorstore") || answer.contains("tool")) score += 20;
        if (request.nodeId().equals("classify") && answer.contains("record")) score += 10;
        return Math.min(100, score);
    }
}
