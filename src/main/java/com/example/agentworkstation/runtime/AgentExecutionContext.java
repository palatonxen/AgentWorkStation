package com.example.agentworkstation.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

public class AgentExecutionContext {

    private String runId;
    private String rootRunId;
    private String parentRunId;
    private String currentRunId;
    private String templateId;
    private String templateName;
    private String publishedAgentId;
    private String serviceGroup;
    private String toolName;
    private String toolCallId;
    private RequestSource requestSource;
    private String conversationId;
    private String uploadKey;
    private Integer runDepth;
    private String userInput;
    private Map<String, Object> inputParams = new LinkedHashMap<>();
    private Map<String, Object> variables = new LinkedHashMap<>();
    private Map<Integer, String> previousStepResults = new LinkedHashMap<>();
    private Boolean finished = false;
    private String finalResult;

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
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

    public String getToolCallId() {
        return toolCallId;
    }

    public void setToolCallId(String toolCallId) {
        this.toolCallId = toolCallId;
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

    public Integer getRunDepth() {
        return runDepth;
    }

    public void setRunDepth(Integer runDepth) {
        this.runDepth = runDepth;
    }

    public String getUserInput() {
        return userInput;
    }

    public void setUserInput(String userInput) {
        this.userInput = userInput;
    }

    public Map<String, Object> getInputParams() {
        return inputParams;
    }

    public void setInputParams(Map<String, Object> inputParams) {
        this.inputParams = inputParams == null ? new LinkedHashMap<>() : new LinkedHashMap<>(inputParams);
    }

    public Map<String, Object> getVariables() {
        return variables;
    }

    public void setVariables(Map<String, Object> variables) {
        this.variables = variables == null ? new LinkedHashMap<>() : new LinkedHashMap<>(variables);
    }

    public Map<Integer, String> getPreviousStepResults() {
        return previousStepResults;
    }

    public void setPreviousStepResults(Map<Integer, String> previousStepResults) {
        this.previousStepResults = previousStepResults == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(previousStepResults);
    }

    public Boolean getFinished() {
        return finished;
    }

    public void setFinished(Boolean finished) {
        this.finished = finished == null ? false : finished;
    }

    public String getFinalResult() {
        return finalResult;
    }

    public void setFinalResult(String finalResult) {
        this.finalResult = finalResult;
    }
}
