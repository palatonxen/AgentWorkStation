package com.example.agentworkstation.recorder;

import com.example.agentworkstation.runtime.RequestSource;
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
@Table(name = "agent_run")
public class AgentRun {

    @Id
    private String id;

    @Column(length = 100)
    private String rootRunId;

    @Column(length = 100)
    private String parentRunId;

    @Column(length = 100)
    private String currentRunId;

    @Column(nullable = false)
    private Integer runDepth = 0;

    @Column(nullable = false, length = 100)
    private String templateId;

    @Column(nullable = false, length = 200)
    private String templateName;

    @Column(length = 100)
    private String publishedAgentId;

    @Column(length = 100)
    private String serviceGroup;

    @Column(length = 100)
    private String toolName;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private RequestSource requestSource;

    @Column(length = 200)
    private String conversationId;

    @Column(length = 500)
    private String uploadKey;

    @Column(length = 200)
    private String toolCallId;

    @Lob
    private String invocationSnapshotJson;

    @Column(length = 200)
    private String graphId;

    @Column(length = 100)
    private String graphVersion;

    @Column(length = 100)
    private String modelProvider;

    @Column(length = 100)
    private String modelName;

    @Column(nullable = false)
    private Integer totalModelCalls = 0;

    @Column(nullable = false)
    private Integer totalToolCalls = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RunStatus status = RunStatus.PENDING;

    @Lob
    private String userInput;

    @Lob
    private String inputParamsJson;

    @Lob
    private String finalResult;

    @Column(length = 4000)
    private String errorMessage;

    @Column(nullable = false)
    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (rootRunId == null) {
            rootRunId = id;
        }
        if (currentRunId == null) {
            currentRunId = id;
        }
        if (runDepth == null) {
            runDepth = 0;
        }
        if (totalModelCalls == null) {
            totalModelCalls = 0;
        }
        if (totalToolCalls == null) {
            totalToolCalls = 0;
        }
        if (status == null) {
            status = RunStatus.PENDING;
        }
        if (startedAt == null) {
            startedAt = LocalDateTime.now();
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRootRunId() {
        return rootRunId;
    }

    public void setRootRunId(String rootRunId) {
        this.rootRunId = rootRunId;
    }

    public String getParentRunId() {
        return parentRunId;
    }

    public void setParentRunId(String parentRunId) {
        this.parentRunId = parentRunId;
    }

    public String getCurrentRunId() {
        return currentRunId;
    }

    public void setCurrentRunId(String currentRunId) {
        this.currentRunId = currentRunId;
    }

    public Integer getRunDepth() {
        return runDepth;
    }

    public void setRunDepth(Integer runDepth) {
        this.runDepth = runDepth;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getTemplateName() {
        return templateName;
    }

    public void setTemplateName(String templateName) {
        this.templateName = templateName;
    }

    public String getPublishedAgentId() {
        return publishedAgentId;
    }

    public void setPublishedAgentId(String publishedAgentId) {
        this.publishedAgentId = publishedAgentId;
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

    public RequestSource getRequestSource() {
        return requestSource;
    }

    public void setRequestSource(RequestSource requestSource) {
        this.requestSource = requestSource;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getUploadKey() {
        return uploadKey;
    }

    public void setUploadKey(String uploadKey) {
        this.uploadKey = uploadKey;
    }

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
    }

    public String getInvocationSnapshotJson() {
        return invocationSnapshotJson;
    }

    public void setInvocationSnapshotJson(String invocationSnapshotJson) {
        this.invocationSnapshotJson = invocationSnapshotJson;
    }

    public String getGraphId() {
        return graphId;
    }

    public void setGraphId(String graphId) {
        this.graphId = graphId;
    }

    public String getGraphVersion() {
        return graphVersion;
    }

    public void setGraphVersion(String graphVersion) {
        this.graphVersion = graphVersion;
    }

    public String getModelProvider() {
        return modelProvider;
    }

    public void setModelProvider(String modelProvider) {
        this.modelProvider = modelProvider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public Integer getTotalModelCalls() {
        return totalModelCalls;
    }

    public void setTotalModelCalls(Integer totalModelCalls) {
        this.totalModelCalls = totalModelCalls;
    }

    public Integer getTotalToolCalls() {
        return totalToolCalls;
    }

    public void setTotalToolCalls(Integer totalToolCalls) {
        this.totalToolCalls = totalToolCalls;
    }

    public RunStatus getStatus() {
        return status;
    }

    public void setStatus(RunStatus status) {
        this.status = status;
    }

    public String getUserInput() {
        return userInput;
    }

    public void setUserInput(String userInput) {
        this.userInput = userInput;
    }

    public String getInputParamsJson() {
        return inputParamsJson;
    }

    public void setInputParamsJson(String inputParamsJson) {
        this.inputParamsJson = inputParamsJson;
    }

    public String getFinalResult() {
        return finalResult;
    }

    public void setFinalResult(String finalResult) {
        this.finalResult = finalResult;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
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
}
