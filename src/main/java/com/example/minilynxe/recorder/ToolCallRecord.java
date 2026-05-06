package com.example.minilynxe.recorder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    @Lob
    private String argumentsJson;

    @Lob
    private String resultJson;

    @Column(length = 4000)
    private String errorMessage;

    @Column(nullable = false)
    private Boolean terminable = false;

    @Column(nullable = false)
    private LocalDateTime calledAt;

    private LocalDateTime finishedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (terminable == null) {
            terminable = false;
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

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Boolean getTerminable() {
        return terminable;
    }

    public void setTerminable(Boolean terminable) {
        this.terminable = terminable;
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
}
