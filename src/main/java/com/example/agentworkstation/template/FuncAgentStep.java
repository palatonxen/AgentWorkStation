package com.example.agentworkstation.template;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "func_agent_step")
public class FuncAgentStep {

    @Id
    private String id;

    @Column(nullable = false)
    private Integer stepOrder;

    @Column(nullable = false, length = 200)
    private String agentName;

    @Column(nullable = false, length = 4000)
    private String instruction;

    @Column(length = 100)
    private String modelName;

    @Column(length = 1000)
    private String expectedOutput;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "func_agent_step_tool", joinColumns = @JoinColumn(name = "step_id"))
    @Column(name = "tool_key")
    private List<String> allowedToolKeys = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "func_agent_step_required_tool", joinColumns = @JoinColumn(name = "step_id"))
    @Column(name = "tool_key")
    private List<String> requiredToolKeys = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ToolChoicePolicy toolChoicePolicy = ToolChoicePolicy.AUTO;

    @Lob
    private String outputContractJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private FuncAgentTemplate template;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }

    public String getId() {
        return id;
    }

    public Integer getStepOrder() {
        return stepOrder;
    }

    public void setStepOrder(Integer stepOrder) {
        this.stepOrder = stepOrder;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getInstruction() {
        return instruction;
    }

    public void setInstruction(String instruction) {
        this.instruction = instruction;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getExpectedOutput() {
        return expectedOutput;
    }

    public void setExpectedOutput(String expectedOutput) {
        this.expectedOutput = expectedOutput;
    }

    public List<String> getAllowedToolKeys() {
        return allowedToolKeys;
    }

    public void setAllowedToolKeys(List<String> allowedToolKeys) {
        this.allowedToolKeys = allowedToolKeys == null ? new ArrayList<>() : new ArrayList<>(allowedToolKeys);
    }

    public List<String> getRequiredToolKeys() {
        return requiredToolKeys;
    }

    public void setRequiredToolKeys(List<String> requiredToolKeys) {
        this.requiredToolKeys = requiredToolKeys == null ? new ArrayList<>() : new ArrayList<>(requiredToolKeys);
    }

    public ToolChoicePolicy getToolChoicePolicy() {
        return toolChoicePolicy;
    }

    public void setToolChoicePolicy(ToolChoicePolicy toolChoicePolicy) {
        this.toolChoicePolicy = toolChoicePolicy == null ? ToolChoicePolicy.AUTO : toolChoicePolicy;
    }

    public String getOutputContractJson() {
        return outputContractJson;
    }

    public void setOutputContractJson(String outputContractJson) {
        this.outputContractJson = outputContractJson;
    }

    public FuncAgentTemplate getTemplate() {
        return template;
    }

    public void setTemplate(FuncAgentTemplate template) {
        this.template = template;
    }
}
