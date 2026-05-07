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
@Table(name = "tool_call_record")
public class ToolCallRecord {

    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String runId;

    @Column(nullable = false, length = 100)
    private String stepRunId;

    @Column(length = 100)
    private String thinkActRecordId;

    @Column(nullable = false, length = 200)
    private String toolKey;

    @Column(nullable = false, length = 100)
    private String serviceGroup;

    @Column(nullable = false, length = 100)
    private String toolName;

    @Column(length = 200)
    private String modelToolName;

    @Lob
    private String argumentsJson;

    @Lob
    private String resultJson;

    @Lob
    private String toolInputJson;

    @Lob
    private String toolOutputJson;

    @Lob
    private String toolContextJson;

    @Column(length = 4000)
    private String errorMessage;

    @Column(length = 100)
    private String childRunId;

    @Column(nullable = false)
    private Boolean terminable = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RunStatus status = RunStatus.RUNNING;

    @Column(nullable = false)
    private LocalDateTime calledAt;

    private LocalDateTime finishedAt;

    private Long durationMs;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (terminable == null) {
            terminable = false;
        }
        if (status == null) {
            status = RunStatus.RUNNING;
        }
        if (calledAt == null) {
            calledAt = LocalDateTime.now();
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

    public String getThinkActRecordId() {
        return thinkActRecordId;
    }

    public void setThinkActRecordId(String thinkActRecordId) {
        this.thinkActRecordId = thinkActRecordId;
    }

    public String getToolKey() {
        return toolKey;
    }

    public void setToolKey(String toolKey) {
        this.toolKey = toolKey;
    }

    public String getServiceGroup() {
        return serviceGroup;
    }

    public void setServiceGroup(String serviceGroup) {
        this.serviceGroup = serviceGroup;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getModelToolName() {
        return modelToolName;
    }

    public void setModelToolName(String modelToolName) {
        this.modelToolName = modelToolName;
    }

    public String getArgumentsJson() {
        return argumentsJson;
    }

    public void setArgumentsJson(String argumentsJson) {
        this.argumentsJson = argumentsJson;
    }

    public String getResultJson() {
        return resultJson;
    }

    public void setResultJson(String resultJson) {
        this.resultJson = resultJson;
    }

    public String getToolInputJson() {
        return toolInputJson;
    }

    public void setToolInputJson(String toolInputJson) {
        this.toolInputJson = toolInputJson;
    }

    public String getToolOutputJson() {
        return toolOutputJson;
    }

    public void setToolOutputJson(String toolOutputJson) {
        this.toolOutputJson = toolOutputJson;
    }

    public String getToolContextJson() {
        return toolContextJson;
    }

    public void setToolContextJson(String toolContextJson) {
        this.toolContextJson = toolContextJson;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getChildRunId() {
        return childRunId;
    }

    public void setChildRunId(String childRunId) {
        this.childRunId = childRunId;
    }

    public Boolean getTerminable() {
        return terminable;
    }

    public void setTerminable(Boolean terminable) {
        this.terminable = terminable;
    }

    public RunStatus getStatus() {
        return status;
    }

    public void setStatus(RunStatus status) {
        this.status = status;
    }

    public LocalDateTime getCalledAt() {
        return calledAt;
    }

    public void setCalledAt(LocalDateTime calledAt) {
        this.calledAt = calledAt;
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
