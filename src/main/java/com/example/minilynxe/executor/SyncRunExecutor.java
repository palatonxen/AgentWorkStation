package com.example.minilynxe.executor;

import com.example.minilynxe.exception.NotFoundException;
import com.example.minilynxe.orchestration.AgentOrchestrator;
import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.recorder.AgentRunRepository;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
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

    private MiniExecutionContext toContext(AgentRun run) {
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
        context.setRequestSource(RequestSource.INTERNAL_TOOL);
        context.setUserInput(run.getUserInput());
        context.setInputParams(readInputParams(run.getInputParamsJson()));
        return context;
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
}
