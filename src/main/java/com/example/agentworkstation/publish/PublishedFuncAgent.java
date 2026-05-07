package com.example.agentworkstation.publish;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "published_func_agent",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_published_func_agent_tool",
                columnNames = {"service_group", "tool_name"}
        )
)
public class PublishedFuncAgent {

    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String templateId;

    @Column(name = "tool_name", nullable = false, length = 100)
    private String toolName;

    @Column(name = "service_group", nullable = false, length = 100)
    private String serviceGroup;

    @Column(length = 1000)
    private String description;

    @Column(length = 4000)
    private String parameterSchemaJson;

    @Column(nullable = false)
    private Boolean enabled = true;

    @Column(nullable = false)
    private LocalDateTime publishedAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        LocalDateTime now = LocalDateTime.now();
        publishedAt = now;
        updatedAt = now;
        if (enabled == null) {
            enabled = true;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public String getId() {
        return id;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getServiceGroup() {
        return serviceGroup;
    }

    public void setServiceGroup(String serviceGroup) {
        this.serviceGroup = serviceGroup;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getParameterSchemaJson() {
        return parameterSchemaJson;
    }

    public void setParameterSchemaJson(String parameterSchemaJson) {
        this.parameterSchemaJson = parameterSchemaJson;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
