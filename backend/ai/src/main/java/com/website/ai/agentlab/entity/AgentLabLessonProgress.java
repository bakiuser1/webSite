package com.website.ai.agentlab.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "agent_lab_lesson_progress")
public class AgentLabLessonProgress {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long userId;
    @Column(nullable = false, length = 64)
    private String lessonId;
    @Column(nullable = false)
    private int score;
    @Column(nullable = false)
    private boolean completed;
    @Column(nullable = false, length = 2048)
    private String lastAnswer;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() { LocalDateTime now = LocalDateTime.now(); createdAt = now; updatedAt = now; }
    @PreUpdate
    public void preUpdate() { updatedAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long value) { userId = value; }
    public String getLessonId() { return lessonId; }
    public void setLessonId(String value) { lessonId = value; }
    public int getScore() { return score; }
    public void setScore(int value) { score = value; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean value) { completed = value; }
    public String getLastAnswer() { return lastAnswer; }
    public void setLastAnswer(String value) { lastAnswer = value; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
