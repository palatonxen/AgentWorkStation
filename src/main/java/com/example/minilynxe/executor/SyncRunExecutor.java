package com.example.minilynxe.executor;

import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.orchestration.AgentOrchestrator;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.AgentRunRepository;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@Deprecated(forRemoval = false)
public class SyncRunExecutor {

    private final AgentRunRepository agentRunRepository;
    private final FuncAgentTemplateRepository templateRepository;
    private final AgentOrchestrator agentOrchestrator;
    private final ObjectMapper objectMapper;

    public SyncRunExecutor(
            AgentRunRepository agentRunRepository,
            FuncAgentTemplateRepository templateRepository,
            AgentOrchestrator agentOrchestrator,
            ObjectMapper objectMapper
    ) {
        this.agentRunRepository = agentRunRepository;
        this.templateRepository = templateRepository;
        this.agentOrchestrator = agentOrchestrator;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AgentRun execute(String runId) {
        AgentRun run = agentRunRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Agent run not found: " + runId));

        FuncAgentTemplate template = templateRepository.findById(run.getTemplateId())
                .orElseThrow(() -> new NotFoundException("Template not found: " + run.getTemplateId()));

        return agentOrchestrator.execute(toContext(run), template, run);
    }

    MiniExecutionContext toContext(AgentRun run) {
        InvocationSnapshot snapshot = readInvocationSnapshot(run.getInvocationSnapshotJson());
        if (snapshot != null) {
            MiniExecutionContext context = snapshot.toExecutionContext();
            context.setRunId(firstNonBlank(context.getRunId(), run.getId()));
            context.setRootRunId(firstNonBlank(context.getRootRunId(), run.getRootRunId()));
            context.setParentRunId(firstNonBlank(context.getParentRunId(), run.getParentRunId()));
            context.setCurrentRunId(firstNonBlank(context.getCurrentRunId(), run.getCurrentRunId()));
            context.setRunDepth(context.getRunDepth() == null ? run.getRunDepth() : context.getRunDepth());
            context.setTemplateId(firstNonBlank(context.getTemplateId(), run.getTemplateId()));
            context.setTemplateName(firstNonBlank(context.getTemplateName(), run.getTemplateName()));
            context.setPublishedAgentId(firstNonBlank(context.getPublishedAgentId(), run.getPublishedAgentId()));
            context.setServiceGroup(firstNonBlank(context.getServiceGroup(), run.getServiceGroup()));
            context.setToolName(firstNonBlank(context.getToolName(), run.getToolName()));
            return context;
        }

        MiniExecutionContext context = new MiniExecutionContext();
        context.setRunId(run.getId());
        context.setRootRunId(run.getRootRunId());
        context.setParentRunId(run.getParentRunId());
        context.setCurrentRunId(run.getCurrentRunId());
        context.setRunDepth(run.getRunDepth());
        context.setTemplateId(run.getTemplateId());
        context.setTemplateName(run.getTemplateName());
        context.setPublishedAgentId(run.getPublishedAgentId());
        context.setServiceGroup(run.getServiceGroup());
        context.setToolName(run.getToolName());
        context.setToolCallId(run.getToolCallId());
        context.setRequestSource(run.getRequestSource());
        context.setConversationId(run.getConversationId());
        context.setUploadKey(run.getUploadKey());
        context.setUserInput(run.getUserInput());
        context.setInputParams(readInputParams(run.getInputParamsJson()));
        return context;
    }

    private InvocationSnapshot readInvocationSnapshot(String invocationSnapshotJson) {
        if (invocationSnapshotJson == null || invocationSnapshotJson.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(invocationSnapshotJson, InvocationSnapshot.class);
        } catch (Exception exception) {
            return null;
        }
    }

    private Map<String, Object> readInputParams(String inputParamsJson) {
        if (inputParamsJson == null || inputParamsJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(inputParamsJson, new TypeReference<>() {
            });
        } catch (Exception exception) {
            return Map.of();
        }
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second == null || second.isBlank() ? null : second;
    }
}
