package com.example.agentworkstation.executor;

import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.recorder.AgentRun;
import com.example.agentworkstation.recorder.AgentRunRepository;
import com.example.agentworkstation.runtime.InvocationSnapshot;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class RunRecoveryService {

    private final AgentRunRepository agentRunRepository;
    private final FuncAgentTemplateRepository templateRepository;
    private final ObjectMapper objectMapper;

    public RunRecoveryService(
            AgentRunRepository agentRunRepository,
            FuncAgentTemplateRepository templateRepository,
            ObjectMapper objectMapper
    ) {
        this.agentRunRepository = agentRunRepository;
        this.templateRepository = templateRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public AgentRun findRun(String runId) {
        return agentRunRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Agent run not found: " + runId));
    }

    @Transactional(readOnly = true)
    public FuncAgentTemplate findTemplateForRun(AgentRun run) {
        FuncAgentTemplate template = templateRepository.findById(run.getTemplateId())
                .orElseThrow(() -> new NotFoundException("Template not found: " + run.getTemplateId()));
        initializeTemplate(template);
        return template;
    }

    public InvocationSnapshot recoverSnapshot(AgentRun run) {
        if (run.getInvocationSnapshotJson() != null && !run.getInvocationSnapshotJson().isBlank()) {
            try {
                return objectMapper.readValue(run.getInvocationSnapshotJson(), InvocationSnapshot.class);
            } catch (Exception exception) {
                throw new IllegalStateException("Invalid invocation snapshot for run: " + run.getId(), exception);
            }
        }
        return snapshotFromRun(run);
    }

    @Transactional
    public AgentRun saveRun(AgentRun run) {
        return agentRunRepository.save(run);
    }

    @SuppressWarnings("unchecked")
    private InvocationSnapshot snapshotFromRun(AgentRun run) {
        Map<String, Object> inputParams = Map.of();
        if (run.getInputParamsJson() != null && !run.getInputParamsJson().isBlank()) {
            try {
                inputParams = objectMapper.readValue(run.getInputParamsJson(), Map.class);
            } catch (Exception ignored) {
                inputParams = Map.of();
            }
        }
        return new InvocationSnapshot(
                run.getId(),
                run.getRootRunId(),
                run.getParentRunId(),
                run.getCurrentRunId(),
                run.getRunDepth(),
                run.getRequestSource(),
                run.getConversationId(),
                run.getUploadKey(),
                run.getUserInput(),
                inputParams,
                run.getTemplateId(),
                run.getTemplateName(),
                run.getPublishedAgentId(),
                run.getServiceGroup(),
                run.getToolName(),
                run.getToolCallId()
        );
    }

    private void initializeTemplate(FuncAgentTemplate template) {
        template.getSteps().size();
        for (FuncAgentStep step : template.getSteps()) {
            step.getAllowedToolKeys().size();
            step.getRequiredToolKeys().size();
        }
    }
}
