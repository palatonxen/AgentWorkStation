package com.example.agentworkstation.recorder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "model_turn_record")
public class ModelTurnRecord {

    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String runId;

    @Column(nullable = false, length = 100)
    private String stepRunId;

    @Column(length = 200)
    private String graphNodeId;

    @Column(nullable = false)
    private Integer roundIndex;

    @Column(length = 100)
    private String modelName;

    @Lob
    private String requestMessagesJson;

    @Lob
    private String responseMessageJson;

    @Column(nullable = false)
    private Boolean hasToolCalls = false;

    @Column(length = 100)
    private String finishReason;

    @Lob
    private String tokenUsageJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RunStatus status = RunStatus.RUNNING;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private Long durationMs;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (hasToolCalls == null) {
            hasToolCalls = false;
        }
        if (status == null) {
            status = RunStatus.RUNNING;
        }
        if (startedAt == null) {
            startedAt = LocalDateTime.now();
        }
    }

    public String getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
    }

    public String getStepRunId() {
        return stepRunId;
    }

    public void setStepRunId(String stepRunId) {
        this.stepRunId = stepRunId;
    }

    public String getGraphNodeId() {
        return graphNodeId;
    }

    public void setGraphNodeId(String graphNodeId) {
        this.graphNodeId = graphNodeId;
    }

    public Integer getRoundIndex() {
        return roundIndex;
    }

    public void setRoundIndex(Integer roundIndex) {
        this.roundIndex = roundIndex;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getRequestMessagesJson() {
        return requestMessagesJson;
    }

    public void setRequestMessagesJson(String requestMessagesJson) {
        this.requestMessagesJson = requestMessagesJson;
    }

    public String getResponseMessageJson() {
        return responseMessageJson;
    }

    public void setResponseMessageJson(String responseMessageJson) {
        this.responseMessageJson = responseMessageJson;
    }

    public Boolean getHasToolCalls() {
        return hasToolCalls;
    }

    public void setHasToolCalls(Boolean hasToolCalls) {
        this.hasToolCalls = hasToolCalls;
    }

    public String getFinishReason() {
        return finishReason;
    }

    public void setFinishReason(String finishReason) {
        this.finishReason = finishReason;
    }

    public String getTokenUsageJson() {
        return tokenUsageJson;
    }

    public void setTokenUsageJson(String tokenUsageJson) {
        this.tokenUsageJson = tokenUsageJson;
    }

    public RunStatus getStatus() {
        return status;
    }

    public void setStatus(RunStatus status) {
        this.status = status;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }
}
